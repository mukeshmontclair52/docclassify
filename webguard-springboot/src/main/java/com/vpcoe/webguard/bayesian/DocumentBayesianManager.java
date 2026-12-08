package com.vpcoe.webguard.bayesian;

import com.vpcoe.webguard.filter.Stemmer;
import com.vpcoe.webguard.filter.StopWordRemover;
import com.vpcoe.webguard.repository.DocumentCategoryRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Manages multiple Bayesian classifiers for document classification.
 * Uses one-vs-rest strategy: each category classifier treats its own docs as
 * positive examples and all other categories' docs as negative examples.
 */
@Component
public class DocumentBayesianManager {

    private static final Logger logger = LoggerFactory.getLogger(DocumentBayesianManager.class);

    private final Map<String, SpamFilter> categoryFilters = new ConcurrentHashMap<>();

    @Value("${doc.classifier.training-dir}")
    private String trainingDir;

    private final DocumentCategoryRepository categoryRepository;
    private final Stemmer stemmer;
    private final StopWordRemover stopWordRemover;

    public DocumentBayesianManager(DocumentCategoryRepository categoryRepository,
                                   Stemmer stemmer,
                                   StopWordRemover stopWordRemover) {
        this.categoryRepository = categoryRepository;
        this.stemmer = stemmer;
        this.stopWordRemover = stopWordRemover;
    }

    @PostConstruct
    public void initialize() {
        logger.info("Initializing DocumentBayesianManager from training dir: {}", trainingDir);
        loadAllFilters();
        logger.info("DocumentBayesianManager initialized with {} category filters", categoryFilters.size());
    }

    /**
     * Load (or reload) all category filters from the training directory.
     * Each subdirectory of trainingDir is a category. All .txt files in that
     * subdirectory are positive training examples (trainSpam). All .txt files
     * from every OTHER category are negative counter-examples (trainGood).
     */
    public void loadAllFilters() {
        Path base = Paths.get(trainingDir);
        if (!Files.exists(base)) {
            logger.warn("Training directory does not exist: {}. No document filters loaded.", trainingDir);
            return;
        }

        // Collect category name -> list of text content
        Map<String, List<String>> categoryTexts = new LinkedHashMap<>();

        try (Stream<Path> dirs = Files.list(base)) {
            dirs.filter(Files::isDirectory).forEach(categoryDir -> {
                String categoryName = categoryDir.getFileName().toString();
                List<String> texts = readAllTextFiles(categoryDir);
                if (!texts.isEmpty()) {
                    categoryTexts.put(categoryName, texts);
                }
            });
        } catch (IOException e) {
            logger.error("Error listing training directories: {}", e.getMessage());
            return;
        }

        if (categoryTexts.isEmpty()) {
            logger.warn("No category training data found in {}", trainingDir);
            return;
        }

        // For each category: train one-vs-rest SpamFilter
        categoryFilters.clear();
        for (String categoryName : categoryTexts.keySet()) {
            SpamFilter filter = new SpamFilter(categoryName);

            // Positive examples: docs in this category
            for (String text : categoryTexts.get(categoryName)) {
                filter.trainSpam(preprocess(text));
            }

            // Negative examples: docs from all other categories
            for (Map.Entry<String, List<String>> other : categoryTexts.entrySet()) {
                if (!other.getKey().equals(categoryName)) {
                    for (String text : other.getValue()) {
                        filter.trainGood(preprocess(text));
                    }
                }
            }

            categoryFilters.put(categoryName, filter);
            logger.info("Trained filter for category '{}': positive_words={}, negative_words={}",
                    categoryName, filter.getTotalSpamWords(), filter.getTotalGoodWords());
        }
    }

    /**
     * Add a positive training example for a specific category and
     * add it as a negative counter-example for all other categories.
     * Does not persist to disk — that is handled by DocumentTrainingService.
     */
    public void trainCategory(String categoryName, String text) {
        String processed = preprocess(text);

        // Ensure a filter exists for this category
        categoryFilters.computeIfAbsent(categoryName, SpamFilter::new);

        // Add positive example to target category
        categoryFilters.get(categoryName).trainSpam(processed);

        // Add negative counter-example to all other existing categories
        for (Map.Entry<String, SpamFilter> entry : categoryFilters.entrySet()) {
            if (!entry.getKey().equals(categoryName)) {
                entry.getValue().trainGood(processed);
            }
        }

        logger.debug("Trained category '{}' with new document", categoryName);
    }

    /**
     * Reload a single category's filter from disk (full retrain for that category).
     */
    public void reloadCategory(String categoryName) {
        Path base = Paths.get(trainingDir);
        Path categoryDir = base.resolve(categoryName);
        if (!Files.exists(categoryDir)) {
            logger.warn("Category directory not found for reload: {}", categoryDir);
            categoryFilters.remove(categoryName);
            return;
        }

        // Collect all category texts for one-vs-rest
        Map<String, List<String>> categoryTexts = new LinkedHashMap<>();
        try (Stream<Path> dirs = Files.list(base)) {
            dirs.filter(Files::isDirectory).forEach(dir -> {
                String name = dir.getFileName().toString();
                List<String> texts = readAllTextFiles(dir);
                if (!texts.isEmpty()) {
                    categoryTexts.put(name, texts);
                }
            });
        } catch (IOException e) {
            logger.error("Error reading training directories during reload: {}", e.getMessage());
            return;
        }

        if (!categoryTexts.containsKey(categoryName)) {
            logger.warn("No training data found for category '{}' during reload", categoryName);
            categoryFilters.remove(categoryName);
            return;
        }

        SpamFilter filter = new SpamFilter(categoryName);
        for (String text : categoryTexts.get(categoryName)) {
            filter.trainSpam(preprocess(text));
        }
        for (Map.Entry<String, List<String>> other : categoryTexts.entrySet()) {
            if (!other.getKey().equals(categoryName)) {
                for (String text : other.getValue()) {
                    filter.trainGood(preprocess(text));
                }
            }
        }

        categoryFilters.put(categoryName, filter);
        logger.info("Reloaded filter for category '{}'", categoryName);
    }

    /**
     * Classify text using all category filters.
     * Returns the category with the highest match probability.
     * If no filters exist, returns an "unknown" result.
     */
    public ClassificationResult classify(String text) {
        Map<String, Double> scores = getAllScores(text);

        if (scores.isEmpty()) {
            return new ClassificationResult("unknown", 0.0, scores, Collections.emptyList());
        }

        // Find category with highest probability
        Map.Entry<String, Double> best = scores.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .orElse(null);

        if (best == null) {
            return new ClassificationResult("unknown", 0.0, scores, Collections.emptyList());
        }

        // Get matched words from the winning category's filter
        String processed = preprocess(text);
        SpamFilter winner = categoryFilters.get(best.getKey());
        List<Map.Entry<String, Double>> matchedWords = winner != null
                ? winner.getMatchedWords(processed, 20)
                : Collections.emptyList();

        return new ClassificationResult(best.getKey(), best.getValue(), scores, matchedWords);
    }

    /**
     * Return match probability score from each category filter for the given text.
     */
    public Map<String, Double> getAllScores(String text) {
        String processed = preprocess(text);
        Map<String, Double> scores = new LinkedHashMap<>();
        for (Map.Entry<String, SpamFilter> entry : categoryFilters.entrySet()) {
            double prob = entry.getValue().getSpamProbability(processed);
            scores.put(entry.getKey(), prob);
        }
        return scores;
    }

    /**
     * Preprocess text: lowercase, remove punctuation/numbers, remove stop words, stem.
     */
    private String preprocess(String text) {
        if (text == null || text.isEmpty()) return "";
        // Lowercase and strip non-alpha
        String cleaned = text.toLowerCase().replaceAll("[^a-z\\s]", " ");
        // Remove stop words
        String noStops = stopWordRemover.removeStopWords(cleaned);
        // Stem each word
        String[] words = noStops.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String word : words) {
            if (word.length() >= 3) {
                String stemmed = stemmer.stem(word);
                if (sb.length() > 0) sb.append(' ');
                sb.append(stemmed);
            }
        }
        return sb.toString();
    }

    private List<String> readAllTextFiles(Path dir) {
        List<String> texts = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir)) {
            files.filter(f -> f.toString().toLowerCase().endsWith(".txt"))
                 .forEach(f -> {
                     try {
                         String content = new String(Files.readAllBytes(f), StandardCharsets.UTF_8);
                         if (!content.isBlank()) {
                             texts.add(content);
                         }
                     } catch (IOException e) {
                         logger.warn("Could not read training file {}: {}", f, e.getMessage());
                     }
                 });
        } catch (IOException e) {
            logger.warn("Could not list files in {}: {}", dir, e.getMessage());
        }
        return texts;
    }

    /**
     * Return the top N words most indicative of the given category, by pSpam score.
     */
    public List<Map.Entry<String, Double>> getTopWords(String categoryName, int n) {
        SpamFilter f = categoryFilters.get(categoryName);
        if (f == null) return Collections.emptyList();
        return f.getTopCategoryWords(n);
    }

    public int getFilterCount() {
        return categoryFilters.size();
    }

    public Set<String> getKnownCategories() {
        return Collections.unmodifiableSet(categoryFilters.keySet());
    }
}
