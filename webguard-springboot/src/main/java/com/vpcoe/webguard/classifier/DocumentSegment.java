package com.vpcoe.webguard.classifier;

import java.util.*;

/**
 * A contiguous group of PDF pages classified as the same document type.
 */
public class DocumentSegment {

    private int segmentIndex;       // 0-based index in the segment list
    private String category;
    private int startPage;          // 1-based, inclusive
    private int endPage;            // 1-based, inclusive
    private double confidence;      // weighted average confidence of pages
    private String confidenceLevel;
    private List<String> entityTypes;        // unique entity types found in segment
    private List<String> topSignals;         // top signal names found
    private List<PageClassificationResult> pages;
    private String snippet;                   // first 300 chars of text from segment

    public DocumentSegment() {
        this.pages = new ArrayList<>();
        this.entityTypes = new ArrayList<>();
        this.topSignals = new ArrayList<>();
    }

    public int getPageCount() { return endPage - startPage + 1; }

    public int getSegmentIndex() { return segmentIndex; }
    public void setSegmentIndex(int segmentIndex) { this.segmentIndex = segmentIndex; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public int getStartPage() { return startPage; }
    public void setStartPage(int startPage) { this.startPage = startPage; }
    public int getEndPage() { return endPage; }
    public void setEndPage(int endPage) { this.endPage = endPage; }
    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }
    public String getConfidenceLevel() { return confidenceLevel; }
    public void setConfidenceLevel(String confidenceLevel) { this.confidenceLevel = confidenceLevel; }
    public List<String> getEntityTypes() { return entityTypes; }
    public void setEntityTypes(List<String> entityTypes) { this.entityTypes = entityTypes; }
    public List<String> getTopSignals() { return topSignals; }
    public void setTopSignals(List<String> topSignals) { this.topSignals = topSignals; }
    public List<PageClassificationResult> getPages() { return pages; }
    public void setPages(List<PageClassificationResult> pages) { this.pages = pages; }
    public String getSnippet() { return snippet; }
    public void setSnippet(String snippet) { this.snippet = snippet; }
}
