package com.vpcoe.webguard.classifier;

import java.util.*;

/**
 * Pre-computed document context shared across all JEV-style decision primitives.
 * Computed once per classification request to avoid redundant processing.
 */
public class DocumentContext {
    private final String rawText;
    private final String preprocessedText;
    private final List<String> unigrams;
    private final List<String> bigrams;
    private final List<String> allTerms; // unigrams + bigrams
    private final List<NamedEntity> entities;
    private final StructureFeatures structure;
    private final String filename;

    public DocumentContext(String rawText, String preprocessedText,
                           List<String> unigrams, List<String> bigrams,
                           List<NamedEntity> entities, StructureFeatures structure,
                           String filename) {
        this.rawText = rawText;
        this.preprocessedText = preprocessedText;
        this.unigrams = Collections.unmodifiableList(unigrams);
        this.bigrams = Collections.unmodifiableList(bigrams);
        List<String> all = new ArrayList<>(unigrams);
        all.addAll(bigrams);
        this.allTerms = Collections.unmodifiableList(all);
        this.entities = Collections.unmodifiableList(entities);
        this.structure = structure;
        this.filename = filename;
    }

    public String getRawText() { return rawText; }
    public String getPreprocessedText() { return preprocessedText; }
    public List<String> getUnigrams() { return unigrams; }
    public List<String> getBigrams() { return bigrams; }
    public List<String> getAllTerms() { return allTerms; }
    public List<NamedEntity> getEntities() { return entities; }
    public StructureFeatures getStructure() { return structure; }
    public String getFilename() { return filename; }
}
