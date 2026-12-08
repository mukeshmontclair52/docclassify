package com.vpcoe.webguard.bayesian;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.stream.Collectors;
import java.util.Collections;
import java.util.AbstractMap;

/**
 * Bayesian spam filter for a specific category.
 * Trains on spam and good text samples, then classifies new text.
 */
public class SpamFilter {

    private static final Logger logger = LoggerFactory.getLogger(SpamFilter.class);

    // Spam probability threshold: above this = spam
    private static final double SPAM_THRESHOLD = 0.9;

    // Number of most "interesting" words to use for classification
    private static final int MAX_INTERESTING_WORDS = 15;

    // Minimum word length for consideration
    private static final int MIN_WORD_LENGTH = 3;

    private final String categoryName;
    private final Map<String, Word> wordMap;
    private int totalSpamWords;
    private int totalGoodWords;

    public SpamFilter(String categoryName) {
        this.categoryName = categoryName;
        this.wordMap = new HashMap<>();
        this.totalSpamWords = 0;
        this.totalGoodWords = 0;
    }

    /**
     * Train the filter on spam text.
     */
    public void trainSpam(String text) {
        if (text == null || text.isEmpty()) return;

        String[] words = tokenize(text);
        for (String word : words) {
            if (word.length() >= MIN_WORD_LENGTH) {
                wordMap.computeIfAbsent(word, Word::new).incrementSpam();
                totalSpamWords++;
            }
        }
        logger.debug("Trained spam for category '{}': {} words processed", categoryName, words.length);
    }

    /**
     * Train the filter on good (non-spam) text.
     */
    public void trainGood(String text) {
        if (text == null || text.isEmpty()) return;

        String[] words = tokenize(text);
        for (String word : words) {
            if (word.length() >= MIN_WORD_LENGTH) {
                wordMap.computeIfAbsent(word, Word::new).incrementGood();
                totalGoodWords++;
            }
        }
        logger.debug("Trained good for category '{}': {} words processed", categoryName, words.length);
    }

    /**
     * Classify the given text as spam or not.
     * Returns true if the text is classified as spam (above threshold).
     */
    public boolean isSpam(String text) {
        if (text == null || text.isEmpty()) return false;
        if (wordMap.isEmpty()) return false;

        double probability = getSpamProbability(text);
        logger.debug("Category '{}' spam probability: {:.4f}", categoryName, probability);
        return probability >= SPAM_THRESHOLD;
    }

    /**
     * Calculate the spam probability for the given text using Bayesian classification.
     * Uses the 15 most "interesting" words (furthest from 0.5 probability).
     */
    public double getSpamProbability(String text) {
        if (text == null || text.isEmpty()) return 0.0;
        if (wordMap.isEmpty()) return 0.0;

        String[] words = tokenize(text);

        // Get Word objects for each unique word in the text
        Map<String, Word> textWords = new LinkedHashMap<>();
        for (String word : words) {
            if (word.length() >= MIN_WORD_LENGTH && !textWords.containsKey(word)) {
                Word w = wordMap.get(word);
                if (w == null) {
                    // Unknown word: assign neutral probability
                    w = new Word(word, 0, 0);
                }
                textWords.put(word, w);
            }
        }

        if (textWords.isEmpty()) return 0.5;

        // Sort by interestingness (furthest from 0.5) and take top N
        List<Word> interestingWords = textWords.values().stream()
                .sorted((a, b) -> Double.compare(b.getInterestingness(), a.getInterestingness()))
                .limit(MAX_INTERESTING_WORDS)
                .collect(Collectors.toList());

        if (interestingWords.isEmpty()) return 0.5;

        // Apply combined Bayes formula:
        // P(spam | words) = prod(pSpam) / [prod(pSpam) + prod(1 - pSpam)]
        double productSpam = 1.0;
        double productGood = 1.0;

        for (Word w : interestingWords) {
            double pSpam = w.getPSpam();
            // Clamp to avoid 0 or 1 extremes
            pSpam = Math.max(0.01, Math.min(0.99, pSpam));
            productSpam *= pSpam;
            productGood *= (1.0 - pSpam);
        }

        if (productSpam + productGood == 0) return 0.5;

        return productSpam / (productSpam + productGood);
    }

    /**
     * Return the top N most "interesting" words found in the text, with their pSpam scores.
     * These are the words that most influenced the classification decision.
     */
    public List<Map.Entry<String, Double>> getMatchedWords(String text, int topN) {
        if (text == null || text.isEmpty() || wordMap.isEmpty()) return Collections.emptyList();
        String[] words = tokenize(text);
        Map<String, Word> textWords = new LinkedHashMap<>();
        for (String word : words) {
            if (word.length() >= MIN_WORD_LENGTH && !textWords.containsKey(word)) {
                Word w = wordMap.get(word);
                if (w != null) textWords.put(word, w); // only known words
            }
        }
        return textWords.entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue().getInterestingness(), a.getValue().getInterestingness()))
                .limit(topN)
                .map(e -> Map.entry(e.getKey(), e.getValue().getPSpam()))
                .collect(Collectors.toList());
    }

    /**
     * Return the top N words most indicative of this category (highest pSpam),
     * filtered to only words that have been trained as spam at least once.
     */
    public List<Map.Entry<String, Double>> getTopCategoryWords(int n) {
        return wordMap.entrySet().stream()
                .filter(e -> e.getValue().getSpamCount() > 0)
                .sorted((a, b) -> Double.compare(b.getValue().getPSpam(), a.getValue().getPSpam()))
                .limit(n)
                .map(e -> new AbstractMap.SimpleImmutableEntry<>(e.getKey(), e.getValue().getPSpam()))
                .collect(Collectors.toList());
    }

    /**
     * Tokenize text into lowercase words.
     */
    private String[] tokenize(String text) {
        if (text == null) return new String[0];
        return text.toLowerCase()
                .replaceAll("[^a-z\\s]", " ")
                .trim()
                .split("\\s+");
    }

    public String getCategoryName() {
        return categoryName;
    }

    public int getWordCount() {
        return wordMap.size();
    }

    public int getTotalSpamWords() {
        return totalSpamWords;
    }

    public int getTotalGoodWords() {
        return totalGoodWords;
    }

    public double getSpamThreshold() {
        return SPAM_THRESHOLD;
    }

    @Override
    public String toString() {
        return String.format("SpamFilter{category='%s', words=%d, spam=%d, good=%d}",
                categoryName, wordMap.size(), totalSpamWords, totalGoodWords);
    }
}
