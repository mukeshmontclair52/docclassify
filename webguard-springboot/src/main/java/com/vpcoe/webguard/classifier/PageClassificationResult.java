package com.vpcoe.webguard.classifier;

import java.util.*;

/**
 * Classification result for a single PDF page.
 */
public class PageClassificationResult {

    private int pageNumber;        // 1-based
    private String category;
    private double confidence;
    private String confidenceLevel; // HIGH / MEDIUM / LOW
    private boolean scanned;        // true if no extractable text
    private String rawText;
    private List<NamedEntity> entities;
    private Map<String, Double> fusionScores;
    private List<DocumentSignal> signals;

    public PageClassificationResult() {
        this.entities = new ArrayList<>();
        this.fusionScores = new LinkedHashMap<>();
        this.signals = new ArrayList<>();
    }

    public int getPageNumber() { return pageNumber; }
    public void setPageNumber(int pageNumber) { this.pageNumber = pageNumber; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }
    public String getConfidenceLevel() { return confidenceLevel; }
    public void setConfidenceLevel(String confidenceLevel) { this.confidenceLevel = confidenceLevel; }
    public boolean isScanned() { return scanned; }
    public void setScanned(boolean scanned) { this.scanned = scanned; }
    public String getRawText() { return rawText; }
    public void setRawText(String rawText) { this.rawText = rawText; }
    public List<NamedEntity> getEntities() { return entities; }
    public void setEntities(List<NamedEntity> entities) { this.entities = entities; }
    public Map<String, Double> getFusionScores() { return fusionScores; }
    public void setFusionScores(Map<String, Double> fusionScores) { this.fusionScores = fusionScores; }
    public List<DocumentSignal> getSignals() { return signals; }
    public void setSignals(List<DocumentSignal> signals) { this.signals = signals; }
}
