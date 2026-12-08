package com.vpcoe.webguard.classifier;

import java.util.List;
import java.util.Map;

/**
 * Result of the 3-layer hybrid document classification, extending the standard
 * Bayesian result with pattern and phrase layer scores plus detected signals.
 */
public class HybridClassificationResult {

    private String category;
    private double confidence;
    private String classificationMethod; // "PATTERN_RULE", "PHRASE_MATCH", "BAYESIAN", "COMBINED"
    private Map<String, Double> allScores;       // final merged scores
    private Map<String, Double> patternScores;   // layer 1 scores
    private Map<String, Double> phraseScores;    // layer 2 scores
    private Map<String, Double> bayesianScores;  // layer 3 scores
    private List<DocumentSignal> signals;        // all detected signals
    private List<Map.Entry<String, Double>> matchedWords; // from bayesian layer
    private String snippet;

    public HybridClassificationResult() {}

    public HybridClassificationResult(String category,
                                      double confidence,
                                      String classificationMethod,
                                      Map<String, Double> allScores,
                                      Map<String, Double> patternScores,
                                      Map<String, Double> phraseScores,
                                      Map<String, Double> bayesianScores,
                                      List<Map.Entry<String, Double>> matchedWords,
                                      List<DocumentSignal> signals,
                                      String snippet) {
        this.category = category;
        this.confidence = confidence;
        this.classificationMethod = classificationMethod;
        this.allScores = allScores;
        this.patternScores = patternScores;
        this.phraseScores = phraseScores;
        this.bayesianScores = bayesianScores;
        this.matchedWords = matchedWords;
        this.signals = signals;
        this.snippet = snippet;
    }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }

    public String getClassificationMethod() { return classificationMethod; }
    public void setClassificationMethod(String classificationMethod) { this.classificationMethod = classificationMethod; }

    public Map<String, Double> getAllScores() { return allScores; }
    public void setAllScores(Map<String, Double> allScores) { this.allScores = allScores; }

    public Map<String, Double> getPatternScores() { return patternScores; }
    public void setPatternScores(Map<String, Double> patternScores) { this.patternScores = patternScores; }

    public Map<String, Double> getPhraseScores() { return phraseScores; }
    public void setPhraseScores(Map<String, Double> phraseScores) { this.phraseScores = phraseScores; }

    public Map<String, Double> getBayesianScores() { return bayesianScores; }
    public void setBayesianScores(Map<String, Double> bayesianScores) { this.bayesianScores = bayesianScores; }

    public List<DocumentSignal> getSignals() { return signals; }
    public void setSignals(List<DocumentSignal> signals) { this.signals = signals; }

    public List<Map.Entry<String, Double>> getMatchedWords() { return matchedWords; }
    public void setMatchedWords(List<Map.Entry<String, Double>> matchedWords) { this.matchedWords = matchedWords; }

    public String getSnippet() { return snippet; }
    public void setSnippet(String snippet) { this.snippet = snippet; }

    @Override
    public String toString() {
        return String.format("HybridClassificationResult{category='%s', confidence=%.4f, method='%s'}",
                category, confidence, classificationMethod);
    }
}
