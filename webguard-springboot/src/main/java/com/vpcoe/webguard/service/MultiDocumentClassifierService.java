package com.vpcoe.webguard.service;

import com.vpcoe.webguard.classifier.*;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Classifies a multi-page PDF by extracting and classifying each page
 * individually, then grouping consecutive same-type pages into segments.
 */
@Service
public class MultiDocumentClassifierService {

    private static final Logger logger = LoggerFactory.getLogger(MultiDocumentClassifierService.class);

    // Pages with fewer than this many characters are considered scanned (no text layer)
    private static final int SCANNED_TEXT_THRESHOLD = 50;

    private final EnhancedHybridClassifier enhancedHybridClassifier;
    private final DocumentClassifierService documentClassifierService;
    private final DocumentSegmenter documentSegmenter;

    public MultiDocumentClassifierService(EnhancedHybridClassifier enhancedHybridClassifier,
                                           DocumentClassifierService documentClassifierService,
                                           DocumentSegmenter documentSegmenter) {
        this.enhancedHybridClassifier = enhancedHybridClassifier;
        this.documentClassifierService = documentClassifierService;
        this.documentSegmenter = documentSegmenter;
    }

    /**
     * Classify a PDF page by page and return segmented result.
     */
    public MultiDocumentResult classifyMultiDocument(MultipartFile file) throws IOException {
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "document.pdf";

        if (!filename.toLowerCase().endsWith(".pdf")) {
            throw new IOException("Multi-document classification only supports PDF files.");
        }

        byte[] pdfBytes = file.getBytes();

        List<PageClassificationResult> pageResults;
        try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
            int totalPages = doc.getNumberOfPages();
            logger.info("Multi-doc classification of '{}': {} pages", filename, totalPages);
            pageResults = new ArrayList<>(totalPages);

            for (int pageIdx = 0; pageIdx < totalPages; pageIdx++) {
                int pageNum = pageIdx + 1;
                String pageText = extractPageText(doc, pageNum);
                PageClassificationResult pageResult = classifyPage(pageNum, pageText);
                pageResults.add(pageResult);
                logger.debug("Page {}/{}: category='{}' confidence={} scanned={}",
                        pageNum, totalPages, pageResult.getCategory(),
                        String.format("%.3f", pageResult.getConfidence()), pageResult.isScanned());
            }
        }

        // Segment the pages
        List<DocumentSegment> segments = documentSegmenter.segment(pageResults);

        // Build summary
        MultiDocumentResult result = new MultiDocumentResult();
        result.setFilename(filename);
        result.setTotalPages(pageResults.size());
        result.setTotalSegments(segments.size());
        result.setScannedPages((int) pageResults.stream().filter(PageClassificationResult::isScanned).count());
        result.setSegments(segments);
        result.setPageResults(pageResults);

        // Category summary: category -> page count
        Map<String, Integer> catSummary = new LinkedHashMap<>();
        for (PageClassificationResult p : pageResults) {
            String cat = p.isScanned() ? "scanned" : p.getCategory();
            catSummary.merge(cat, 1, Integer::sum);
        }
        // Sort by count descending
        catSummary = catSummary.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue,
                        (a, b) -> a, LinkedHashMap::new));
        result.setCategorySummary(catSummary);

        logger.info("Multi-doc '{}': {} pages -> {} segments", filename, pageResults.size(), segments.size());
        return result;
    }

    /**
     * Extract text from a single page (1-based page number).
     */
    private String extractPageText(PDDocument doc, int pageNumber) {
        try {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setStartPage(pageNumber);
            stripper.setEndPage(pageNumber);
            return stripper.getText(doc);
        } catch (IOException e) {
            logger.warn("Failed to extract text from page {}: {}", pageNumber, e.getMessage());
            return "";
        }
    }

    /**
     * Classify a single page's text.
     */
    private PageClassificationResult classifyPage(int pageNum, String rawText) {
        PageClassificationResult result = new PageClassificationResult();
        result.setPageNumber(pageNum);
        result.setRawText(rawText != null ? rawText : "");

        boolean scanned = rawText == null || rawText.trim().length() < SCANNED_TEXT_THRESHOLD;
        result.setScanned(scanned);

        if (scanned) {
            result.setCategory("scanned");
            result.setConfidence(0.0);
            result.setConfidenceLevel("LOW");
            return result;
        }

        try {
            String preprocessed = documentClassifierService.preprocess(rawText);
            EnhancedClassificationResult enhanced = enhancedHybridClassifier.classify(rawText, preprocessed, "page-" + pageNum);

            result.setCategory(enhanced.getCategory());
            result.setConfidence(enhanced.getConfidence());
            result.setConfidenceLevel(enhanced.getConfidenceLevel());
            result.setEntities(enhanced.getEntities() != null ? enhanced.getEntities() : Collections.emptyList());
            result.setFusionScores(enhanced.getFusionScores() != null ? enhanced.getFusionScores() : Collections.emptyMap());
            result.setSignals(enhanced.getSignals() != null ? enhanced.getSignals() : Collections.emptyList());
        } catch (Exception e) {
            logger.warn("Classification failed for page {}: {}", pageNum, e.getMessage());
            result.setCategory("unknown");
            result.setConfidence(0.0);
            result.setConfidenceLevel("LOW");
        }

        return result;
    }
}
