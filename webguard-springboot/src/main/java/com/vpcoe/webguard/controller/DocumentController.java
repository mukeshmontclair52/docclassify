package com.vpcoe.webguard.controller;

import com.vpcoe.webguard.bayesian.ClassificationResult;
import com.vpcoe.webguard.bayesian.DocumentBayesianManager;
import com.vpcoe.webguard.classifier.DocumentSegment;
import com.vpcoe.webguard.classifier.DocumentSignal;
import com.vpcoe.webguard.classifier.EnhancedClassificationResult;
import com.vpcoe.webguard.classifier.EnhancedHybridClassifier;
import com.vpcoe.webguard.classifier.HybridClassificationResult;
import com.vpcoe.webguard.classifier.MultiDocumentResult;
import com.vpcoe.webguard.classifier.NamedEntity;
import com.vpcoe.webguard.classifier.PageClassificationResult;
import com.vpcoe.webguard.model.ClassifiedDocument;
import com.vpcoe.webguard.model.DocumentCategory;
import com.vpcoe.webguard.model.TrainingDocument;
import com.vpcoe.webguard.repository.ClassifiedDocumentRepository;
import com.vpcoe.webguard.repository.DocumentCategoryRepository;
import com.vpcoe.webguard.service.DocumentClassifierService;
import com.vpcoe.webguard.service.DocumentTrainingService;
import com.vpcoe.webguard.service.MultiDocumentClassifierService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * REST controller for document classification and training management.
 */
@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private static final Logger logger = LoggerFactory.getLogger(DocumentController.class);

    private final DocumentClassifierService documentClassifierService;
    private final DocumentTrainingService documentTrainingService;
    private final ClassifiedDocumentRepository classifiedDocumentRepository;
    private final DocumentCategoryRepository documentCategoryRepository;
    private final DocumentBayesianManager documentBayesianManager;
    private final EnhancedHybridClassifier enhancedHybridClassifier;
    private final MultiDocumentClassifierService multiDocumentClassifierService;

    public DocumentController(DocumentClassifierService documentClassifierService,
                               DocumentTrainingService documentTrainingService,
                               ClassifiedDocumentRepository classifiedDocumentRepository,
                               DocumentCategoryRepository documentCategoryRepository,
                               DocumentBayesianManager documentBayesianManager,
                               EnhancedHybridClassifier enhancedHybridClassifier,
                               MultiDocumentClassifierService multiDocumentClassifierService) {
        this.documentClassifierService = documentClassifierService;
        this.documentTrainingService = documentTrainingService;
        this.classifiedDocumentRepository = classifiedDocumentRepository;
        this.documentCategoryRepository = documentCategoryRepository;
        this.documentBayesianManager = documentBayesianManager;
        this.enhancedHybridClassifier = enhancedHybridClassifier;
        this.multiDocumentClassifierService = multiDocumentClassifierService;
    }

    /**
     * POST /api/documents/classify
     * Upload a document and get a classification result.
     * Now delegates to the hybrid classifier and returns extended fields
     * (backward-compatible: category, confidence, allScores, matchedWords, snippet
     * are still present; new fields: classificationMethod, patternScores,
     * phraseScores, bayesianScores, signals).
     */
    @PostMapping("/classify")
    public ResponseEntity<?> classifyDocument(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "No file provided"));
        }
        try {
            EnhancedClassificationResult result = documentClassifierService.classifyEnhanced(file);
            return ResponseEntity.ok(buildEnhancedResponse(result));
        } catch (IOException e) {
            logger.error("Error classifying document: {}", e.getMessage());
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * POST /api/documents/classify/hybrid
     * Returns the full 8-layer enhanced result (same as /classify).
     */
    @PostMapping("/classify/hybrid")
    public ResponseEntity<?> classifyHybrid(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "No file provided"));
        }
        try {
            EnhancedClassificationResult result = documentClassifierService.classifyEnhanced(file);
            return ResponseEntity.ok(buildEnhancedResponse(result));
        } catch (IOException e) {
            logger.error("Error in hybrid classification: {}", e.getMessage());
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * POST /api/documents/classify/legacy
     * Legacy 3-layer hybrid classifier endpoint.
     */
    @PostMapping("/classify/legacy")
    public ResponseEntity<?> classifyLegacy(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "No file provided"));
        }
        try {
            HybridClassificationResult result = documentClassifierService.classifyHybrid(file);
            return ResponseEntity.ok(buildHybridResponse(result, file.getOriginalFilename()));
        } catch (IOException e) {
            logger.error("Error in legacy classification: {}", e.getMessage());
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * POST /api/documents/classify/batch
     * Upload multiple documents and get classification results for each.
     */
    @PostMapping("/classify/batch")
    public ResponseEntity<?> classifyBatch(@RequestParam("files") List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "No files provided"));
        }
        List<Map<String, Object>> results = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file.isEmpty()) continue;
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("filename", file.getOriginalFilename());
            try {
                ClassificationResult result = documentClassifierService.classify(file);
                entry.put("category", result.getCategory());
                entry.put("confidence", result.getConfidence());
                entry.put("allScores", result.getAllScores());
                entry.put("matchedWords", buildMatchedWordsList(result.getMatchedWords()));
                entry.put("error", null);
            } catch (IOException e) {
                entry.put("category", null);
                entry.put("confidence", 0.0);
                entry.put("allScores", Collections.emptyMap());
                entry.put("matchedWords", Collections.emptyList());
                entry.put("error", e.getMessage());
                logger.error("Error classifying file {}: {}", file.getOriginalFilename(), e.getMessage());
            }
            results.add(entry);
        }
        return ResponseEntity.ok(Map.of("results", results));
    }

    /**
     * POST /api/documents/train/{category}
     * Upload a training document for the given category.
     */
    @PostMapping("/train/{category}")
    public ResponseEntity<?> uploadTrainingDoc(@PathVariable String category,
                                                @RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "No file provided"));
        }
        try {
            documentTrainingService.uploadTrainingDocument(category, file);
            return ResponseEntity.ok(Map.of("message", "Training document uploaded successfully",
                    "category", category, "filename", file.getOriginalFilename()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (IOException e) {
            logger.error("Error uploading training document: {}", e.getMessage());
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * GET /api/documents/categories
     * List all document categories.
     */
    @GetMapping("/categories")
    public ResponseEntity<List<DocumentCategory>> getCategories() {
        return ResponseEntity.ok(documentCategoryRepository.findAll());
    }

    /**
     * GET /api/documents/categories/{id}/stats
     * Return stats for a specific category including top indicative words.
     */
    @GetMapping("/categories/{id}/stats")
    public ResponseEntity<?> getCategoryStats(@PathVariable Long id) {
        Optional<DocumentCategory> opt = documentCategoryRepository.findById(id);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        DocumentCategory cat = opt.get();
        List<Map.Entry<String, Double>> topWordEntries = documentBayesianManager.getTopWords(cat.getName(), 10);
        List<Map<String, Object>> topWords = new ArrayList<>();
        for (Map.Entry<String, Double> e : topWordEntries) {
            Map<String, Object> w = new LinkedHashMap<>();
            w.put("word", e.getKey());
            w.put("pSpam", e.getValue());
            topWords.add(w);
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("name", cat.getName());
        response.put("trainingDocCount", cat.getTrainingDocCount());
        response.put("topWords", topWords);
        return ResponseEntity.ok(response);
    }

    /**
     * POST /api/documents/categories
     * Create a new document category.
     */
    @PostMapping("/categories")
    public ResponseEntity<?> createCategory(@RequestBody Map<String, String> body) {
        String name = body.get("name");
        String description = body.getOrDefault("description", "");
        if (name == null || name.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Category name is required"));
        }
        try {
            DocumentCategory created = documentTrainingService.createCategory(name.trim(), description);
            return ResponseEntity.ok(created);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (IOException e) {
            logger.error("Error creating category: {}", e.getMessage());
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * DELETE /api/documents/categories/{id}
     * Delete a category and all its training documents.
     */
    @DeleteMapping("/categories/{id}")
    public ResponseEntity<?> deleteCategory(@PathVariable Long id) {
        try {
            documentTrainingService.deleteCategory(id);
            return ResponseEntity.ok(Map.of("message", "Category deleted"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (IOException e) {
            logger.error("Error deleting category: {}", e.getMessage());
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * GET /api/documents/training/{category}
     * List training documents for a category.
     */
    @GetMapping("/training/{category}")
    public ResponseEntity<List<TrainingDocument>> getTrainingDocs(@PathVariable String category) {
        return ResponseEntity.ok(documentTrainingService.getTrainingDocuments(category));
    }

    /**
     * DELETE /api/documents/training/{id}
     * Delete a training document.
     */
    @DeleteMapping("/training/{id}")
    public ResponseEntity<?> deleteTrainingDoc(@PathVariable Long id) {
        try {
            documentTrainingService.deleteTrainingDocument(id);
            return ResponseEntity.ok(Map.of("message", "Training document deleted"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (IOException e) {
            logger.error("Error deleting training document: {}", e.getMessage());
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * GET /api/documents/history
     * Paginated, filterable history.
     * Query params: category, fileType, minConf, page (0-based), size (default 20)
     */
    @GetMapping("/history")
    public ResponseEntity<?> getHistory(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String fileType,
            @RequestParam(required = false) Double minConf,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        List<ClassifiedDocument> all = classifiedDocumentRepository.findAll()
                .stream()
                .sorted(Comparator.comparing(ClassifiedDocument::getClassifiedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());

        // Apply filters
        if (category != null && !category.isBlank()) {
            String cat = category.trim().toLowerCase();
            all = all.stream()
                    .filter(d -> d.getPredictedCategory() != null &&
                            d.getPredictedCategory().toLowerCase().contains(cat))
                    .collect(Collectors.toList());
        }
        if (fileType != null && !fileType.isBlank()) {
            String ft = fileType.trim().toLowerCase();
            all = all.stream()
                    .filter(d -> d.getFileType() != null &&
                            d.getFileType().toLowerCase().contains(ft))
                    .collect(Collectors.toList());
        }
        if (minConf != null) {
            double threshold = minConf;
            all = all.stream()
                    .filter(d -> d.getConfidence() >= threshold)
                    .collect(Collectors.toList());
        }

        long totalElements = all.size();
        int fromIndex = page * size;
        int toIndex = Math.min(fromIndex + size, all.size());
        List<ClassifiedDocument> pageContent = fromIndex >= all.size()
                ? Collections.emptyList()
                : all.subList(fromIndex, toIndex);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("content", pageContent);
        response.put("totalElements", totalElements);
        response.put("page", page);
        response.put("size", size);
        return ResponseEntity.ok(response);
    }

    /**
     * GET /api/documents/history/export?format=csv
     * Export classification history as CSV.
     */
    @GetMapping("/history/export")
    public ResponseEntity<String> exportHistory(@RequestParam(defaultValue = "csv") String format) {
        List<ClassifiedDocument> all = classifiedDocumentRepository.findAll()
                .stream()
                .sorted(Comparator.comparing(ClassifiedDocument::getClassifiedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        StringBuilder sb = new StringBuilder();
        sb.append("filename,fileType,predictedCategory,confidence,classifiedAt\n");
        for (ClassifiedDocument d : all) {
            sb.append(csvEscape(d.getOriginalFilename())).append(',');
            sb.append(csvEscape(d.getFileType())).append(',');
            sb.append(csvEscape(d.getPredictedCategory())).append(',');
            sb.append(String.format("%.4f", d.getConfidence())).append(',');
            sb.append(d.getClassifiedAt() != null ? d.getClassifiedAt().format(fmt) : "").append('\n');
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv"));
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"history.csv\"");
        return ResponseEntity.ok().headers(headers).body(sb.toString());
    }

    /**
     * DELETE /api/documents/history/{id}
     * Delete a single history entry.
     */
    @DeleteMapping("/history/{id}")
    public ResponseEntity<?> deleteHistory(@PathVariable Long id) {
        if (!classifiedDocumentRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        classifiedDocumentRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("message", "History entry deleted"));
    }

    /**
     * DELETE /api/documents/history
     * Clear all history entries.
     */
    @DeleteMapping("/history")
    public ResponseEntity<?> clearHistory() {
        classifiedDocumentRepository.deleteAll();
        return ResponseEntity.ok(Map.of("message", "History cleared"));
    }

    /**
     * POST /api/documents/retrain
     * Retrain all Bayesian filters from scratch.
     */
    @PostMapping("/retrain")
    public ResponseEntity<?> retrainAll() {
        documentTrainingService.retrainAll();
        return ResponseEntity.ok(Map.of("message", "All filters retrained successfully"));
    }

    /**
     * GET /api/documents/stats
     * Return classification statistics.
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        long totalClassified = classifiedDocumentRepository.count();
        List<DocumentCategory> categories = documentCategoryRepository.findAll();

        Map<String, Long> perCategoryCount = new LinkedHashMap<>();
        for (DocumentCategory cat : categories) {
            long count = classifiedDocumentRepository.findByPredictedCategory(cat.getName()).size();
            perCategoryCount.put(cat.getName(), count);
        }

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalClassified", totalClassified);
        stats.put("totalCategories", categories.size());
        stats.put("perCategoryClassified", perCategoryCount);
        stats.put("categories", categories);

        return ResponseEntity.ok(stats);
    }

    /**
     * POST /api/documents/history/{id}/correct
     * User feedback: correct the classification of a previously classified document.
     * Trains the EnhancedHybridClassifier and DocumentBayesianManager on the correction.
     */
    @PostMapping("/history/{id}/correct")
    public ResponseEntity<?> correctClassification(
            @PathVariable Long id,
            @RequestParam String correctCategory) {

        Optional<ClassifiedDocument> opt = classifiedDocumentRepository.findById(id);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        ClassifiedDocument doc = opt.get();
        String snippet = doc.getExtractedTextSnippet();

        if (snippet != null && !snippet.isBlank()) {
            // Train both the Bayesian manager and the enhanced classifier on the corrected label
            documentBayesianManager.trainCategory(correctCategory, snippet);
            enhancedHybridClassifier.trainOnDocument(correctCategory, snippet, snippet);
            logger.info("User correction: document id={} reclassified as '{}' and used for training", id, correctCategory);
        }

        // Update the stored category
        doc.setPredictedCategory(correctCategory);
        ClassifiedDocument saved = classifiedDocumentRepository.save(doc);

        return ResponseEntity.ok(saved);
    }

    // ==================== Private helpers ====================

    /**
     * Build the enhanced JSON response map from an EnhancedClassificationResult.
     * Includes all 8-layer scores plus backward-compatible fields.
     */
    private Map<String, Object> buildEnhancedResponse(EnhancedClassificationResult result) {
        Map<String, Object> response = new LinkedHashMap<>();
        // Backward-compatible fields
        response.put("category", result.getCategory());
        response.put("confidence", result.getConfidence());
        response.put("allScores", result.getCalibratedScores());
        response.put("matchedWords", buildMatchedWordsList(result.getMatchedWords()));
        response.put("filename", result.getFilename());
        response.put("snippet", result.getSnippet() != null ? result.getSnippet() : "");
        response.put("classificationMethod", result.getClassificationMethod());
        // Enhanced fields
        response.put("confidenceLevel", result.getConfidenceLevel());
        response.put("entropy", result.getEntropy());
        response.put("rawFusionScore", result.getRawFusionScore());
        response.put("calibratedScores", result.getCalibratedScores());
        response.put("fusionScores", result.getFusionScores());
        response.put("patternScores", result.getPatternScores());
        response.put("nerScores", result.getNerScores());
        response.put("structureScores", result.getStructureScores());
        response.put("phraseScores", result.getPhraseScores());
        response.put("tfidfScores", result.getTfidfScores());
        response.put("cosineScores", result.getCosineScores());
        response.put("cooccurrenceScores", result.getCooccurrenceScores());
        response.put("bayesianScores", result.getBayesianScores());
        response.put("signals", buildSignalsList(result.getSignals()));
        response.put("entities", buildEntitiesList(result.getEntities()));
        if (result.getStructureFeatures() != null) {
            response.put("structureFeatures", result.getStructureFeatures().toString());
        }
        return response;
    }

    private List<Map<String, Object>> buildEntitiesList(List<NamedEntity> entities) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (entities == null) return list;
        for (NamedEntity e : entities) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", e.getType().name());
            m.put("value", e.getValue());
            m.put("offset", e.getStartOffset());
            list.add(m);
        }
        return list;
    }

    /**
     * Build the full hybrid JSON response map.
     */
    private Map<String, Object> buildHybridResponse(HybridClassificationResult result, String filename) {
        Map<String, Object> response = new LinkedHashMap<>();
        // Backward-compatible fields
        response.put("category", result.getCategory());
        response.put("confidence", result.getConfidence());
        response.put("allScores", result.getAllScores());
        response.put("matchedWords", buildMatchedWordsList(result.getMatchedWords()));
        response.put("filename", filename);
        response.put("snippet", result.getSnippet() != null ? result.getSnippet() : "");
        // New hybrid fields
        response.put("classificationMethod", result.getClassificationMethod());
        response.put("patternScores", result.getPatternScores());
        response.put("phraseScores", result.getPhraseScores());
        response.put("bayesianScores", result.getBayesianScores());
        response.put("signals", buildSignalsList(result.getSignals()));
        return response;
    }

    private List<Map<String, Object>> buildSignalsList(List<DocumentSignal> signals) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (signals == null) return list;
        for (DocumentSignal s : signals) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", s.getName());
            m.put("description", s.getDescription());
            m.put("layer", s.getLayer());
            m.put("weight", s.getWeight());
            m.put("matchedText", s.getMatchedText());
            list.add(m);
        }
        return list;
    }

    private List<Map<String, Object>> buildMatchedWordsList(List<Map.Entry<String, Double>> matchedWords) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map.Entry<String, Double> e : matchedWords) {
            Map<String, Object> w = new LinkedHashMap<>();
            w.put("word", e.getKey());
            w.put("pSpam", e.getValue());
            w.put("signal", e.getValue() >= 0.5 ? "positive" : "negative");
            list.add(w);
        }
        return list;
    }

    private String csvEscape(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    /**
     * POST /api/documents/classify/multi
     * Classify a multi-page PDF page by page and return segmented results.
     * Each contiguous group of pages of the same type becomes a DocumentSegment.
     */
    @PostMapping("/classify/multi")
    public ResponseEntity<?> classifyMultiDocument(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "No file provided"));
        }
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "";
        if (!filename.toLowerCase().endsWith(".pdf")) {
            return ResponseEntity.badRequest().body(Map.of("error", "Multi-document classification only supports PDF files"));
        }
        try {
            MultiDocumentResult result = multiDocumentClassifierService.classifyMultiDocument(file);
            return ResponseEntity.ok(buildMultiDocResponse(result));
        } catch (IOException e) {
            logger.error("Multi-doc classification error: {}", e.getMessage());
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    private Map<String, Object> buildMultiDocResponse(MultiDocumentResult result) {
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("filename", result.getFilename());
        resp.put("totalPages", result.getTotalPages());
        resp.put("totalSegments", result.getTotalSegments());
        resp.put("scannedPages", result.getScannedPages());
        resp.put("categorySummary", result.getCategorySummary());

        // Segments
        List<Map<String, Object>> segs = new ArrayList<>();
        for (DocumentSegment seg : result.getSegments()) {
            Map<String, Object> s = new LinkedHashMap<>();
            s.put("segmentIndex", seg.getSegmentIndex());
            s.put("category", seg.getCategory());
            s.put("startPage", seg.getStartPage());
            s.put("endPage", seg.getEndPage());
            s.put("pageCount", seg.getPageCount());
            s.put("confidence", seg.getConfidence());
            s.put("confidenceLevel", seg.getConfidenceLevel());
            s.put("entityTypes", seg.getEntityTypes());
            s.put("topSignals", seg.getTopSignals());
            String snippet = seg.getSnippet();
            s.put("snippet", snippet != null && snippet.length() > 200
                    ? snippet.substring(0, 200) : snippet);
            // Include per-page data inside each segment
            List<Map<String, Object>> segPageList = new ArrayList<>();
            if (seg.getPages() != null) {
                for (PageClassificationResult p : seg.getPages()) {
                    Map<String, Object> pg = new LinkedHashMap<>();
                    pg.put("pageNumber", p.getPageNumber());
                    pg.put("category", p.getCategory());
                    pg.put("confidence", p.getConfidence());
                    pg.put("confidenceLevel", p.getConfidenceLevel());
                    pg.put("scanned", p.isScanned());
                    pg.put("entities", p.getEntities() != null
                            ? p.getEntities().stream()
                                    .map(e -> Map.of("type", e.getType().name(), "value", e.getValue()))
                                    .collect(Collectors.toList())
                            : Collections.emptyList());
                    segPageList.add(pg);
                }
            }
            s.put("pages", segPageList);
            segs.add(s);
        }
        resp.put("segments", segs);

        // Per-page results (compact, top-level)
        List<Map<String, Object>> pages = new ArrayList<>();
        for (PageClassificationResult p : result.getPageResults()) {
            Map<String, Object> pg = new LinkedHashMap<>();
            pg.put("page", p.getPageNumber());
            pg.put("category", p.getCategory());
            pg.put("confidence", p.getConfidence());
            pg.put("confidenceLevel", p.getConfidenceLevel());
            pg.put("scanned", p.isScanned());
            pg.put("entityTypes", p.getEntities() != null
                    ? p.getEntities().stream()
                            .map(e -> e.getType().name())
                            .distinct()
                            .collect(Collectors.toList())
                    : Collections.emptyList());
            pg.put("signalCount", p.getSignals() != null ? p.getSignals().size() : 0);
            pages.add(pg);
        }
        resp.put("pages", pages);

        return resp;
    }
}
