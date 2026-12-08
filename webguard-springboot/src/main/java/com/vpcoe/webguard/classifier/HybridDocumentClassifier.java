package com.vpcoe.webguard.classifier;

import com.vpcoe.webguard.bayesian.ClassificationResult;
import com.vpcoe.webguard.bayesian.DocumentBayesianManager;
import com.vpcoe.webguard.filter.Stemmer;
import com.vpcoe.webguard.filter.StopWordRemover;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 3-layer hybrid document classifier.
 *
 * Layer 1 — PatternRuleClassifier: regex rules, weight 50%
 * Layer 2 — PhraseSignalClassifier: multi-word phrases, weight 30%
 * Layer 3 — DocumentBayesianManager: Bayesian NB, weight 20%
 *
 * Merging strategy:
 *   combined[cat] = pattern[cat]*0.50 + phrase[cat]*0.30 + bayesian[cat]*0.20
 * If any pattern score > 0.85 for a category, that category is boosted to
 * max(combined[cat], patternScore * 0.95) to trust high-confidence pattern hits.
 * Final scores are normalised so the maximum is 1.0.
 */
@Component
public class HybridDocumentClassifier {

    private static final Logger logger = LoggerFactory.getLogger(HybridDocumentClassifier.class);

    private static final double PATTERN_WEIGHT  = 0.50;
    private static final double PHRASE_WEIGHT   = 0.30;
    private static final double BAYESIAN_WEIGHT = 0.20;
    private static final double PATTERN_BOOST_THRESHOLD = 0.85;

    private final PatternRuleClassifier patternRuleClassifier;
    private final PhraseSignalClassifier phraseSignalClassifier;
    private final DocumentBayesianManager documentBayesianManager;
    private final Stemmer stemmer;
    private final StopWordRemover stopWordRemover;

    public HybridDocumentClassifier(PatternRuleClassifier patternRuleClassifier,
                                    PhraseSignalClassifier phraseSignalClassifier,
                                    DocumentBayesianManager documentBayesianManager,
                                    Stemmer stemmer,
                                    StopWordRemover stopWordRemover) {
        this.patternRuleClassifier = patternRuleClassifier;
        this.phraseSignalClassifier = phraseSignalClassifier;
        this.documentBayesianManager = documentBayesianManager;
        this.stemmer = stemmer;
        this.stopWordRemover = stopWordRemover;
    }

    /**
     * Run all three layers and return a combined HybridClassificationResult.
     */
    public HybridClassificationResult classify(String rawText) {
        if (rawText == null) rawText = "";

        // ----- Layer 1: Pattern rules (run on raw text) -----
        Map<String, Double> patternScores = patternRuleClassifier.classify(rawText);
        List<DocumentSignal> signals = new ArrayList<>(patternRuleClassifier.detectSignals(rawText));

        // ----- Layer 2: Phrase signals (run on raw text, lowercased internally) -----
        Map<String, Double> phraseScores = phraseSignalClassifier.classify(rawText);
        signals.addAll(phraseSignalClassifier.detectSignals(rawText));

        // ----- Layer 3: Bayesian (preprocessed text) -----
        String processed = preprocess(rawText);
        Map<String, Double> bayesianScores = documentBayesianManager.getAllScores(processed);
        ClassificationResult bayesianResult = documentBayesianManager.classify(processed);

        // ----- Merge scores -----
        Map<String, Double> combined = mergeScores(patternScores, phraseScores, bayesianScores);

        // ----- Pick winner -----
        String category = combined.entrySet().stream()
            .max(Map.Entry.comparingByValue())
            .map(Map.Entry::getKey)
            .orElse("unknown");
        double confidence = combined.getOrDefault(category, 0.0);

        // ----- Determine which layer drove the decision -----
        String method = determineMethod(category, patternScores, phraseScores, bayesianScores);

        logger.info("Hybrid classification: category='{}', confidence={}, method='{}'",
                category, String.format("%.4f", confidence), method);

        return new HybridClassificationResult(
            category,
            confidence,
            method,
            combined,
            patternScores,
            phraseScores,
            bayesianScores,
            bayesianResult.getMatchedWords(),
            signals,
            ""  // snippet is set by the caller (service layer)
        );
    }

    // ---- Score merging ----

    private Map<String, Double> mergeScores(Map<String, Double> pattern,
                                             Map<String, Double> phrase,
                                             Map<String, Double> bayesian) {
        // Collect all known categories from all three layers
        Set<String> allCategories = new LinkedHashSet<>();
        allCategories.addAll(pattern.keySet());
        allCategories.addAll(phrase.keySet());
        allCategories.addAll(bayesian.keySet());

        Map<String, Double> combined = new LinkedHashMap<>();
        for (String cat : allCategories) {
            double p  = pattern.getOrDefault(cat, 0.0);
            double ph = phrase.getOrDefault(cat, 0.0);
            double b  = bayesian.getOrDefault(cat, 0.0);
            double score = p * PATTERN_WEIGHT + ph * PHRASE_WEIGHT + b * BAYESIAN_WEIGHT;

            // Boost: if pattern has very high confidence for this category, trust it heavily
            if (p > PATTERN_BOOST_THRESHOLD) {
                score = Math.max(score, p * 0.95);
            }
            combined.put(cat, score);
        }

        // Normalise so the maximum value is 1.0
        double max = combined.values().stream().mapToDouble(Double::doubleValue).max().orElse(1.0);
        if (max > 0) {
            combined.replaceAll((k, v) -> v / max);
        }
        return combined;
    }

    // ---- Method determination ----

    private String determineMethod(String category,
                                   Map<String, Double> pattern,
                                   Map<String, Double> phrase,
                                   Map<String, Double> bayesian) {
        double ps  = pattern.getOrDefault(category, 0.0);
        double phs = phrase.getOrDefault(category, 0.0);
        double bs  = bayesian.getOrDefault(category, 0.0);
        if (ps > 0.7)  return "PATTERN_RULE";
        if (phs > 0.6) return "PHRASE_MATCH";
        if (bs > 0.5)  return "BAYESIAN";
        return "COMBINED";
    }

    // ---- Text preprocessing (same as DocumentBayesianManager) ----

    private String preprocess(String text) {
        if (text == null || text.isEmpty()) return "";
        String cleaned = text.toLowerCase().replaceAll("[^a-z\\s]", " ");
        String noStops = stopWordRemover.removeStopWords(cleaned);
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
}
