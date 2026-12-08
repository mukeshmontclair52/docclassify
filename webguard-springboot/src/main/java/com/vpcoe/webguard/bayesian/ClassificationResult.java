package com.vpcoe.webguard.bayesian;

import java.util.List;
import java.util.Map;

/**
 * Result of a multi-class Bayesian document classification.
 */
public class ClassificationResult {

    private final String category;
    private final double confidence;
    private final Map<String, Double> allScores;
    // Top words that most influenced the winning category decision: word -> pSpam (0=good indicator, 1=category indicator)
    private final List<Map.Entry<String, Double>> matchedWords;

    public ClassificationResult(String category, double confidence,
                                 Map<String, Double> allScores,
                                 List<Map.Entry<String, Double>> matchedWords) {
        this.category = category;
        this.confidence = confidence;
        this.allScores = allScores;
        this.matchedWords = matchedWords;
    }

    public String getCategory() { return category; }
    public double getConfidence() { return confidence; }
    public Map<String, Double> getAllScores() { return allScores; }
    public List<Map.Entry<String, Double>> getMatchedWords() { return matchedWords; }

    @Override
    public String toString() {
        return String.format("ClassificationResult{category='%s', confidence=%.4f}", category, confidence);
    }
}
