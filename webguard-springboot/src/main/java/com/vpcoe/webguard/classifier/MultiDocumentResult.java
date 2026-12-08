package com.vpcoe.webguard.classifier;

import java.util.*;

/**
 * Result of multi-document segmentation on a single PDF.
 */
public class MultiDocumentResult {

    private String filename;
    private int totalPages;
    private int totalSegments;
    private int scannedPages;        // pages with no extractable text
    private List<DocumentSegment> segments;
    private List<PageClassificationResult> pageResults; // all pages in order
    private Map<String, Integer> categorySummary;       // category -> page count

    public MultiDocumentResult() {
        this.segments = new ArrayList<>();
        this.pageResults = new ArrayList<>();
        this.categorySummary = new LinkedHashMap<>();
    }

    public String getFilename() { return filename; }
    public void setFilename(String filename) { this.filename = filename; }
    public int getTotalPages() { return totalPages; }
    public void setTotalPages(int totalPages) { this.totalPages = totalPages; }
    public int getTotalSegments() { return totalSegments; }
    public void setTotalSegments(int totalSegments) { this.totalSegments = totalSegments; }
    public int getScannedPages() { return scannedPages; }
    public void setScannedPages(int scannedPages) { this.scannedPages = scannedPages; }
    public List<DocumentSegment> getSegments() { return segments; }
    public void setSegments(List<DocumentSegment> segments) { this.segments = segments; }
    public List<PageClassificationResult> getPageResults() { return pageResults; }
    public void setPageResults(List<PageClassificationResult> pageResults) { this.pageResults = pageResults; }
    public Map<String, Integer> getCategorySummary() { return categorySummary; }
    public void setCategorySummary(Map<String, Integer> categorySummary) { this.categorySummary = categorySummary; }
}
