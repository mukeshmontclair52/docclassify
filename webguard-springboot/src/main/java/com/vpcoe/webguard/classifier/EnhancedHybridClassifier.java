package com.vpcoe.webguard.classifier;

import com.vpcoe.webguard.bayesian.DocumentBayesianManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.*;

/**
 * JEV-style 8-layer hybrid document classifier.
 *
 * Layers and weights:
 *   1. Pattern Rules      22% — regex structural fingerprints
 *   2. NER Entities       18% — typed entity signals (IBAN, MRZ, EIN, etc.)
 *   3. Structure           9% — layout features (table, number density, etc.)
 *   4. Phrase Signals     13% — multi-word phrase matching
 *   5. TF-IDF N-gram      13% — term frequency × inverse doc frequency + bigrams
 *   6. Cosine Similarity   9% — vector space similarity
 *   7. Co-occurrence       5% — word pair association scoring
 *   8. Bayesian (audit)    0% — retained as audit / tiebreaker reference
 *   9. Laya Multilingual  11% — mmBERT-base, 100+ languages, graceful fallback
 */
@Component
public class EnhancedHybridClassifier {

    private static final Logger logger = LoggerFactory.getLogger(EnhancedHybridClassifier.class);

    private static final double W_PATTERN   = 0.22;
    private static final double W_NER       = 0.18;
    private static final double W_STRUCTURE = 0.09;
    private static final double W_PHRASE    = 0.13;
    private static final double W_TFIDF     = 0.13;
    private static final double W_COSINE    = 0.09;
    private static final double W_COOCCUR   = 0.05;
    private static final double W_LAYA      = 0.11;

    private final PatternRuleClassifier patternClassifier;
    private final PhraseSignalClassifier phraseClassifier;
    private final NerEntityExtractor nerExtractor;
    private final DocumentStructureAnalyzer structureAnalyzer;
    private final TfIdfVectorizer tfidfVectorizer;
    private final CooccurrenceScorer cooccurrenceScorer;
    private final ProbabilityCalibrator calibrator;
    private final DocumentBayesianManager bayesianManager;
    private final LayaDecisionPrimitive layaPrimitive;

    private final ExecutorService executor = Executors.newWorkStealingPool();

    public EnhancedHybridClassifier(PatternRuleClassifier patternClassifier,
                                     PhraseSignalClassifier phraseClassifier,
                                     NerEntityExtractor nerExtractor,
                                     DocumentStructureAnalyzer structureAnalyzer,
                                     TfIdfVectorizer tfidfVectorizer,
                                     CooccurrenceScorer cooccurrenceScorer,
                                     ProbabilityCalibrator calibrator,
                                     DocumentBayesianManager bayesianManager,
                                     LayaDecisionPrimitive layaPrimitive) {
        this.patternClassifier = patternClassifier;
        this.phraseClassifier = phraseClassifier;
        this.nerExtractor = nerExtractor;
        this.structureAnalyzer = structureAnalyzer;
        this.tfidfVectorizer = tfidfVectorizer;
        this.cooccurrenceScorer = cooccurrenceScorer;
        this.calibrator = calibrator;
        this.bayesianManager = bayesianManager;
        this.layaPrimitive = layaPrimitive;
    }

    /**
     * Train all learnable layers on a new document for a category.
     */
    public void trainOnDocument(String categoryName, String preprocessedText, String rawText) {
        tfidfVectorizer.train(categoryName, preprocessedText);
        cooccurrenceScorer.train(categoryName, preprocessedText);
        logger.debug("Trained TF-IDF and co-occurrence for category '{}'", categoryName);
    }

    /**
     * Log known categories after initialization.
     */
    public void reloadFromBayesianManager() {
        logger.info("EnhancedHybridClassifier ready. TF-IDF categories: {}", tfidfVectorizer.getKnownCategories());
    }

    /**
     * Build a DocumentContext for a document, computing all shared features once.
     */
    public DocumentContext buildContext(String rawText, String preprocessedText, String filename) {
        List<NamedEntity> entities = nerExtractor.extractEntities(rawText);
        StructureFeatures structure = structureAnalyzer.analyzeStructure(rawText);

        List<String> allTerms = tfidfVectorizer.extractTerms(preprocessedText);
        List<String> unigrams = new ArrayList<>();
        List<String> bigrams = new ArrayList<>();
        for (String t : allTerms) {
            if (t.contains("_")) bigrams.add(t);
            else unigrams.add(t);
        }

        return new DocumentContext(rawText, preprocessedText, unigrams, bigrams, entities, structure, filename);
    }

    /**
     * Classify a document using all 8 layers in parallel (JEV-style).
     */
    public EnhancedClassificationResult classify(String rawText, String preprocessedText, String filename) {
        DocumentContext ctx = buildContext(rawText, preprocessedText, filename);
        return classifyWithContext(ctx, preprocessedText);
    }

    /**
     * Classify using a pre-built DocumentContext.
     */
    public EnhancedClassificationResult classifyWithContext(DocumentContext ctx, String preprocessedText) {
        // === LAYER 1: Pattern Rules ===
        Future<Map<String, Double>> patternFuture = executor.submit(() ->
                patternClassifier.scoreAllCategories(ctx.getRawText()));

        // === LAYER 2: NER ===
        Future<Map<String, Double>> nerFuture = executor.submit(() -> {
            Set<String> knownCats = getAllKnownCategories();
            return nerExtractor.scoreAllCategories(ctx.getEntities(), knownCats);
        });

        // === LAYER 3: Structure ===
        Future<Map<String, Double>> structureFuture = executor.submit(() ->
                structureAnalyzer.scoreAllCategories(ctx.getStructure()));

        // === LAYER 4: Phrase Signals ===
        Future<Map<String, Double>> phraseFuture = executor.submit(() ->
                phraseClassifier.scoreAllCategories(ctx.getRawText()));

        // === LAYER 5: TF-IDF ===
        Future<Map<String, Double>> tfidfFuture = executor.submit(() ->
                tfidfVectorizer.scoreAllCategories(preprocessedText));

        // === LAYER 6: Cosine Similarity ===
        Future<Map<String, Double>> cosineFuture = executor.submit(() -> {
            Map<String, Double> docVec = tfidfVectorizer.getDocumentVector(preprocessedText);
            Map<String, Double> scores = new LinkedHashMap<>();
            for (String cat : tfidfVectorizer.getKnownCategories()) {
                scores.put(cat, tfidfVectorizer.cosineSimilarity(docVec, tfidfVectorizer.getCategoryVector(cat)));
            }
            return scores;
        });

        // === LAYER 7: Co-occurrence ===
        Future<Map<String, Double>> cooccurFuture = executor.submit(() ->
                cooccurrenceScorer.scoreAllCategories(preprocessedText));

        // === LAYER 8: Bayesian (audit/reference) ===
        Future<Map<String, Double>> bayesianFuture = executor.submit(() ->
                bayesianManager.getAllScores(preprocessedText));

        // === LAYER 9: Laya Multilingual (mmBERT-base, 100+ languages) ===
        Future<Map<String, Double>> layaFuture = executor.submit(() ->
                layaPrimitive.scoreAllCategories(ctx.getRawText()));

        // Collect all layer results
        Map<String, Double> patternScores  = getResult(patternFuture,  "pattern");
        Map<String, Double> nerScores      = getResult(nerFuture,      "ner");
        Map<String, Double> structureScores = getResult(structureFuture, "structure");
        Map<String, Double> phraseScores   = getResult(phraseFuture,   "phrase");
        Map<String, Double> tfidfScores    = getResult(tfidfFuture,    "tfidf");
        Map<String, Double> cosineScores   = getResult(cosineFuture,   "cosine");
        Map<String, Double> cooccurScores  = getResult(cooccurFuture,  "cooccur");
        Map<String, Double> bayesianScores = getResult(bayesianFuture, "bayesian");
        Map<String, Double> layaScores     = getResult(layaFuture,     "laya");

        // === Weighted Score Fusion ===
        Set<String> allCategories = getAllKnownCategories();
        Map<String, Double> fusionScores = new LinkedHashMap<>();

        for (String cat : allCategories) {
            // If Laya returned scores, use them; otherwise distribute its weight
            // across the other layers proportionally (so total still sums to 1.0)
            double layaScore = layaScores.getOrDefault(cat, -1.0);
            double effectiveLaya = layaScore >= 0 ? W_LAYA : 0.0;
            double scaleFactor = layaScore >= 0 ? 1.0 : 1.0 / (1.0 - W_LAYA);

            double score = scaleFactor * (
                    W_PATTERN   * patternScores.getOrDefault(cat, 0.0) +
                    W_NER       * nerScores.getOrDefault(cat, 0.0) +
                    W_STRUCTURE * structureScores.getOrDefault(cat, 0.0) +
                    W_PHRASE    * phraseScores.getOrDefault(cat, 0.0) +
                    W_TFIDF     * tfidfScores.getOrDefault(cat, 0.0) +
                    W_COSINE    * cosineScores.getOrDefault(cat, 0.0) +
                    W_COOCCUR   * cooccurScores.getOrDefault(cat, 0.0))
                    + effectiveLaya * Math.max(0.0, layaScore);
            fusionScores.put(cat, score);
        }

        // === Calibration ===
        Map<String, Double> calibratedScores = calibrator.calibrate(fusionScores);
        double entropy = calibrator.computeEntropy(calibratedScores);
        // Confidence level based on fusion score gap (winner vs second place)
        ProbabilityCalibrator.ConfidenceLevel confLevel = computeConfidenceLevel(fusionScores);
        String winnerCategory = fusionScores.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElseGet(() -> calibrator.getWinningCategory(calibratedScores));

        double winnerFusion = fusionScores.getOrDefault(winnerCategory, 0.0);
        // Confidence = raw fusion score (weighted signal strength, naturally in [0,1]).
        // More honest than softmax probability across 10 categories — 0.58 means
        // "58% of weighted signals point to this category" which is interpretable.
        // calibratedScores is still used for ranking and distribution display.
        double winnerConfidence = winnerFusion;

        String classificationMethod = determineDominantMethod(winnerCategory,
                patternScores, nerScores, structureScores, phraseScores, tfidfScores);

        List<DocumentSignal> signals = new ArrayList<>();
        signals.addAll(patternClassifier.getSignalsForCategory(ctx.getRawText(), winnerCategory));
        signals.addAll(phraseClassifier.getSignalsForCategory(ctx.getRawText(), winnerCategory));

        List<Map.Entry<String, Double>> matchedWords = bayesianManager.classify(preprocessedText).getMatchedWords();

        // Build result
        EnhancedClassificationResult result = new EnhancedClassificationResult();
        result.setCategory(winnerCategory);
        result.setConfidence(winnerConfidence);
        result.setRawFusionScore(winnerFusion);
        result.setClassificationMethod(classificationMethod);
        result.setConfidenceLevel(confLevel.name());
        result.setEntropy(entropy);
        result.setCalibratedScores(calibratedScores);
        result.setFusionScores(fusionScores);
        result.setPatternScores(patternScores);
        result.setNerScores(nerScores);
        result.setStructureScores(structureScores);
        result.setPhraseScores(phraseScores);
        result.setTfidfScores(tfidfScores);
        result.setCosineScores(cosineScores);
        result.setCooccurrenceScores(cooccurScores);
        result.setBayesianScores(bayesianScores);
        result.setLayaScores(layaScores);
        result.setLayaAvailable(layaPrimitive.isSidecarAvailable() && layaPrimitive.isEnabled());
        result.setSignals(signals);
        result.setEntities(ctx.getEntities());
        result.setStructureFeatures(ctx.getStructure());
        result.setMatchedWords(matchedWords);
        result.setFilename(ctx.getFilename());
        result.setSnippet(ctx.getRawText().length() > 500
                ? ctx.getRawText().substring(0, 500) : ctx.getRawText());

        logger.info("Classified '{}' -> category='{}' confidence={} method={} level={}",
                ctx.getFilename(), winnerCategory,
                String.format("%.3f", winnerConfidence), classificationMethod, confLevel);

        return result;
    }

    /**
     * Confidence level based on the gap between the winner and second-place fusion score.
     * Large gap = HIGH confidence. Small gap = ambiguous = LOW.
     */
    private ProbabilityCalibrator.ConfidenceLevel computeConfidenceLevel(Map<String, Double> fusionScores) {
        List<Double> sorted = fusionScores.values().stream()
                .sorted(Comparator.reverseOrder())
                .toList();
        if (sorted.size() < 2) return ProbabilityCalibrator.ConfidenceLevel.HIGH;
        double gap = sorted.get(0) - sorted.get(1);
        if (gap >= 0.25) return ProbabilityCalibrator.ConfidenceLevel.HIGH;
        if (gap >= 0.10) return ProbabilityCalibrator.ConfidenceLevel.MEDIUM;
        return ProbabilityCalibrator.ConfidenceLevel.LOW;
    }

    private String determineDominantMethod(String category,
                                            Map<String, Double> patternScores,
                                            Map<String, Double> nerScores,
                                            Map<String, Double> structureScores,
                                            Map<String, Double> phraseScores,
                                            Map<String, Double> tfidfScores) {
        double pattern   = patternScores.getOrDefault(category, 0.0);
        double ner       = nerScores.getOrDefault(category, 0.0);
        double structure = structureScores.getOrDefault(category, 0.0);
        double phrase    = phraseScores.getOrDefault(category, 0.0);
        double tfidf     = tfidfScores.getOrDefault(category, 0.0);

        if (pattern >= 0.85) return "PATTERN_RULE";
        if (ner >= 0.80)     return "NER_ENTITY";
        if (phrase >= 0.60)  return "PHRASE_SIGNAL";
        if (tfidf >= 0.50)   return "TFIDF_COSINE";
        if (structure >= 0.60) return "STRUCTURE";
        return "ENSEMBLE";
    }

    private Set<String> getAllKnownCategories() {
        Set<String> cats = new LinkedHashSet<>();
        cats.addAll(bayesianManager.getKnownCategories());
        cats.addAll(tfidfVectorizer.getKnownCategories());
        // Always include standard categories
        cats.addAll(Arrays.asList(
                "passport", "banking-statement", "w2-form", "tax-return",
                "kyc-document", "loan-application", "account-opening",
                "mortgage-application", "investment-statement", "government-id"
        ));
        return cats;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Double> getResult(Future<Map<String, Double>> future, String name) {
        try {
            Map<String, Double> result = future.get(5, TimeUnit.SECONDS);
            return result != null ? result : Collections.emptyMap();
        } catch (Exception e) {
            logger.warn("Layer '{}' timed out or failed: {}", name, e.getMessage());
            return Collections.emptyMap();
        }
    }
}
