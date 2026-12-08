package com.vpcoe.webguard.service;

import com.vpcoe.webguard.bayesian.ClassificationResult;
import com.vpcoe.webguard.classifier.EnhancedClassificationResult;
import com.vpcoe.webguard.classifier.EnhancedHybridClassifier;
import com.vpcoe.webguard.classifier.HybridClassificationResult;
import com.vpcoe.webguard.classifier.HybridDocumentClassifier;
import com.vpcoe.webguard.filter.Stemmer;
import com.vpcoe.webguard.filter.StopWordRemover;
import com.vpcoe.webguard.model.ClassifiedDocument;
import com.vpcoe.webguard.repository.ClassifiedDocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;

/**
 * Orchestrates document classification: parse -> preprocess -> classify -> persist history.
 * Primary path uses EnhancedHybridClassifier (8-layer JEV-style).
 * Legacy HybridDocumentClassifier is retained for backward-compatible endpoints.
 */
@Service
public class DocumentClassifierService {

    private static final Logger logger = LoggerFactory.getLogger(DocumentClassifierService.class);

    private final DocumentParserService documentParserService;
    private final EnhancedHybridClassifier enhancedHybridClassifier;
    private final HybridDocumentClassifier hybridDocumentClassifier;
    private final ClassifiedDocumentRepository classifiedDocumentRepository;
    private final Stemmer stemmer;
    private final StopWordRemover stopWordRemover;

    public DocumentClassifierService(DocumentParserService documentParserService,
                                      EnhancedHybridClassifier enhancedHybridClassifier,
                                      HybridDocumentClassifier hybridDocumentClassifier,
                                      ClassifiedDocumentRepository classifiedDocumentRepository,
                                      Stemmer stemmer,
                                      StopWordRemover stopWordRemover) {
        this.documentParserService = documentParserService;
        this.enhancedHybridClassifier = enhancedHybridClassifier;
        this.hybridDocumentClassifier = hybridDocumentClassifier;
        this.classifiedDocumentRepository = classifiedDocumentRepository;
        this.stemmer = stemmer;
        this.stopWordRemover = stopWordRemover;
    }

    /**
     * Classify using the 8-layer EnhancedHybridClassifier.
     * This is now the primary classification path.
     */
    public EnhancedClassificationResult classifyEnhanced(MultipartFile file) throws IOException {
        String rawText = documentParserService.extractText(file);
        String preprocessedText = preprocess(rawText);
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "unknown";

        EnhancedClassificationResult result = enhancedHybridClassifier.classify(rawText, preprocessedText, filename);

        String snippet = rawText.length() > 500 ? rawText.substring(0, 500) : rawText;
        String fileType = documentParserService.getFileType(filename);

        ClassifiedDocument record = new ClassifiedDocument(
                filename,
                fileType,
                result.getCategory(),
                result.getConfidence(),
                snippet
        );
        classifiedDocumentRepository.save(record);

        logger.info("Enhanced classification of '{}': category='{}' confidence={} method={}",
                filename, result.getCategory(),
                String.format("%.4f", result.getConfidence()),
                result.getClassificationMethod());
        return result;
    }

    /**
     * Classify an uploaded document file using the legacy Bayesian-only path.
     * Kept for backward compatibility; internally delegates to classifyHybrid.
     */
    public ClassificationResult classify(MultipartFile file) throws IOException {
        HybridClassificationResult hybrid = classifyHybrid(file);
        return new ClassificationResult(
                hybrid.getCategory(),
                hybrid.getConfidence(),
                hybrid.getAllScores(),
                hybrid.getMatchedWords()
        );
    }

    /**
     * Classify using the original 3-layer hybrid classifier (legacy path).
     */
    public HybridClassificationResult classifyHybrid(MultipartFile file) throws IOException {
        String rawText = documentParserService.extractText(file);

        HybridClassificationResult result = hybridDocumentClassifier.classify(rawText);

        String snippet = rawText.length() > 500 ? rawText.substring(0, 500) : rawText;
        result.setSnippet(snippet);

        String fileType = documentParserService.getFileType(file.getOriginalFilename());

        ClassifiedDocument record = new ClassifiedDocument(
                file.getOriginalFilename(),
                fileType,
                result.getCategory(),
                result.getConfidence(),
                snippet
        );
        classifiedDocumentRepository.save(record);

        logger.info("Hybrid classified '{}' as '{}' (method={}) with confidence {}",
                file.getOriginalFilename(), result.getCategory(),
                result.getClassificationMethod(), result.getConfidence());
        return result;
    }

    /**
     * Preprocess raw text: lowercase, remove non-alpha, remove stop words, stem.
     */
    public String preprocess(String text) {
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
