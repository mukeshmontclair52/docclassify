package com.vpcoe.webguard.classifier;

import java.util.*;

/**
 * Enhanced classification result from the 9-layer JEV-style classifier.
 */
public class EnhancedClassificationResult {

    private String category;
    private double confidence;           // calibrated probability (0.0–1.0)
    private double rawFusionScore;       // pre-calibration weighted fusion score
    private String classificationMethod; // dominant layer name
    private String confidenceLevel;      // HIGH / MEDIUM / LOW
    private double entropy;              // Shannon entropy of calibrated distribution

    private Map<String, Double> calibratedScores;
    private Map<String, Double> fusionScores;
    private Map<String, Double> primitiveScores;

    // Per-layer scores
    private Map<String, Double> patternScores;
    private Map<String, Double> nerScores;
    private Map<String, Double> structureScores;
    private Map<String, Double> phraseScores;
    private Map<String, Double> tfidfScores;
    private Map<String, Double> cosineScores;
    private Map<String, Double> cooccurrenceScores;
    private Map<String, Double> bayesianScores;
    private Map<String, Double> layaScores;
    private boolean layaAvailable;

    private List<DocumentSignal> signals;
    private List<NamedEntity> entities;
    private StructureFeatures structureFeatures;
    private List<Map.Entry<String, Double>> matchedWords;

    private String snippet;
    private String filename;

    public EnhancedClassificationResult() {
        this.signals = new ArrayList<>();
        this.entities = new ArrayList<>();
        this.matchedWords = new ArrayList<>();
        this.calibratedScores = new LinkedHashMap<>();
        this.fusionScores = new LinkedHashMap<>();
        this.primitiveScores = new LinkedHashMap<>();
        this.patternScores = new LinkedHashMap<>();
        this.nerScores = new LinkedHashMap<>();
        this.structureScores = new LinkedHashMap<>();
        this.phraseScores = new LinkedHashMap<>();
        this.tfidfScores = new LinkedHashMap<>();
        this.cosineScores = new LinkedHashMap<>();
        this.cooccurrenceScores = new LinkedHashMap<>();
        this.bayesianScores = new LinkedHashMap<>();
        this.layaScores = new LinkedHashMap<>();
    }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }

    public double getRawFusionScore() { return rawFusionScore; }
    public void setRawFusionScore(double rawFusionScore) { this.rawFusionScore = rawFusionScore; }

    public String getClassificationMethod() { return classificationMethod; }
    public void setClassificationMethod(String classificationMethod) { this.classificationMethod = classificationMethod; }

    public String getConfidenceLevel() { return confidenceLevel; }
    public void setConfidenceLevel(String confidenceLevel) { this.confidenceLevel = confidenceLevel; }

    public double getEntropy() { return entropy; }
    public void setEntropy(double entropy) { this.entropy = entropy; }

    public Map<String, Double> getCalibratedScores() { return calibratedScores; }
    public void setCalibratedScores(Map<String, Double> calibratedScores) { this.calibratedScores = calibratedScores; }

    public Map<String, Double> getFusionScores() { return fusionScores; }
    public void setFusionScores(Map<String, Double> fusionScores) { this.fusionScores = fusionScores; }

    public Map<String, Double> getPrimitiveScores() { return primitiveScores; }
    public void setPrimitiveScores(Map<String, Double> primitiveScores) { this.primitiveScores = primitiveScores; }

    public Map<String, Double> getPatternScores() { return patternScores; }
    public void setPatternScores(Map<String, Double> patternScores) { this.patternScores = patternScores; }

    public Map<String, Double> getNerScores() { return nerScores; }
    public void setNerScores(Map<String, Double> nerScores) { this.nerScores = nerScores; }

    public Map<String, Double> getStructureScores() { return structureScores; }
    public void setStructureScores(Map<String, Double> structureScores) { this.structureScores = structureScores; }

    public Map<String, Double> getPhraseScores() { return phraseScores; }
    public void setPhraseScores(Map<String, Double> phraseScores) { this.phraseScores = phraseScores; }

    public Map<String, Double> getTfidfScores() { return tfidfScores; }
    public void setTfidfScores(Map<String, Double> tfidfScores) { this.tfidfScores = tfidfScores; }

    public Map<String, Double> getCosineScores() { return cosineScores; }
    public void setCosineScores(Map<String, Double> cosineScores) { this.cosineScores = cosineScores; }

    public Map<String, Double> getCooccurrenceScores() { return cooccurrenceScores; }
    public void setCooccurrenceScores(Map<String, Double> cooccurrenceScores) { this.cooccurrenceScores = cooccurrenceScores; }

    public Map<String, Double> getBayesianScores() { return bayesianScores; }
    public void setBayesianScores(Map<String, Double> bayesianScores) { this.bayesianScores = bayesianScores; }

    public Map<String, Double> getLayaScores() { return layaScores; }
    public void setLayaScores(Map<String, Double> layaScores) { this.layaScores = layaScores; }

    public boolean isLayaAvailable() { return layaAvailable; }
    public void setLayaAvailable(boolean layaAvailable) { this.layaAvailable = layaAvailable; }

    public List<DocumentSignal> getSignals() { return signals; }
    public void setSignals(List<DocumentSignal> signals) { this.signals = signals; }

    public List<NamedEntity> getEntities() { return entities; }
    public void setEntities(List<NamedEntity> entities) { this.entities = entities; }

    public StructureFeatures getStructureFeatures() { return structureFeatures; }
    public void setStructureFeatures(StructureFeatures structureFeatures) { this.structureFeatures = structureFeatures; }

    public List<Map.Entry<String, Double>> getMatchedWords() { return matchedWords; }
    public void setMatchedWords(List<Map.Entry<String, Double>> matchedWords) { this.matchedWords = matchedWords; }

    public String getSnippet() { return snippet; }
    public void setSnippet(String snippet) { this.snippet = snippet; }

    public String getFilename() { return filename; }
    public void setFilename(String filename) { this.filename = filename; }
}
