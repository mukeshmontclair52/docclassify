package com.vpcoe.webguard.classifier;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * TF-IDF vectorizer with N-gram support (unigrams + bigrams).
 * Supports cosine similarity scoring for document classification.
 * Thread-safe for reads after training is complete.
 */
@Component
public class TfIdfVectorizer {

    // categoryName -> (term -> count)
    private final Map<String, Map<String, Integer>> categoryTermCounts = new ConcurrentHashMap<>();
    // categoryName -> total term count
    private final Map<String, Integer> categoryTotalTerms = new ConcurrentHashMap<>();
    // term -> number of categories containing this term (document frequency)
    private final Map<String, Integer> documentFrequency = new ConcurrentHashMap<>();

    /**
     * Train the vectorizer on a category's text.
     */
    public void train(String categoryName, String text) {
        List<String> terms = extractTerms(text);
        if (terms.isEmpty()) return;

        Map<String, Integer> counts = categoryTermCounts.computeIfAbsent(categoryName, k -> new ConcurrentHashMap<>());
        for (String term : terms) {
            counts.merge(term, 1, Integer::sum);
        }
        categoryTotalTerms.merge(categoryName, terms.size(), Integer::sum);

        // Update document frequency: count unique terms per category addition
        new HashSet<>(terms).forEach(term -> documentFrequency.merge(term, 1, Integer::sum));
    }

    /**
     * Compute the TF-IDF vector for a document.
     */
    public Map<String, Double> getDocumentVector(String text) {
        List<String> terms = extractTerms(text);
        if (terms.isEmpty()) return Collections.emptyMap();

        Map<String, Integer> termCount = new HashMap<>();
        for (String t : terms) termCount.merge(t, 1, Integer::sum);

        int total = terms.size();
        int numCategories = Math.max(categoryTermCounts.size(), 1);
        Map<String, Double> vector = new HashMap<>();

        for (Map.Entry<String, Integer> e : termCount.entrySet()) {
            String term = e.getKey();
            double tf = (double) e.getValue() / total;
            int df = documentFrequency.getOrDefault(term, 0);
            // Smoothed IDF with +1 to avoid division by zero
            double idf = Math.log((double)(numCategories + 1) / (df + 1)) + 1.0;
            if (idf > 0) vector.put(term, tf * idf);
        }
        return vector;
    }

    /**
     * Get the aggregated TF-IDF vector for a category's training corpus.
     */
    public Map<String, Double> getCategoryVector(String categoryName) {
        Map<String, Integer> counts = categoryTermCounts.getOrDefault(categoryName, Collections.emptyMap());
        int total = Math.max(categoryTotalTerms.getOrDefault(categoryName, 1), 1);
        int numCategories = Math.max(categoryTermCounts.size(), 1);

        Map<String, Double> vector = new HashMap<>();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            String term = e.getKey();
            double tf = (double) e.getValue() / total;
            int df = documentFrequency.getOrDefault(term, 0);
            double idf = Math.log((double)(numCategories + 1) / (df + 1)) + 1.0;
            if (idf > 0) vector.put(term, tf * idf);
        }
        return vector;
    }

    /**
     * Compute cosine similarity between two TF-IDF vectors.
     */
    public double cosineSimilarity(Map<String, Double> v1, Map<String, Double> v2) {
        if (v1.isEmpty() || v2.isEmpty()) return 0.0;
        double dot = 0.0, norm1 = 0.0, norm2 = 0.0;
        for (Map.Entry<String, Double> e : v1.entrySet()) {
            double val2 = v2.getOrDefault(e.getKey(), 0.0);
            dot += e.getValue() * val2;
            norm1 += e.getValue() * e.getValue();
        }
        for (double val : v2.values()) norm2 += val * val;
        if (norm1 == 0 || norm2 == 0) return 0.0;
        return dot / (Math.sqrt(norm1) * Math.sqrt(norm2));
    }

    /**
     * Score document text against a specific category using cosine similarity.
     */
    public double scoreForCategory(String text, String categoryName) {
        return cosineSimilarity(getDocumentVector(text), getCategoryVector(categoryName));
    }

    /**
     * Score document text against all known categories.
     */
    public Map<String, Double> scoreAllCategories(String text) {
        Map<String, Double> docVec = getDocumentVector(text);
        Map<String, Double> results = new LinkedHashMap<>();
        for (String cat : categoryTermCounts.keySet()) {
            results.put(cat, cosineSimilarity(docVec, getCategoryVector(cat)));
        }
        return results;
    }

    /**
     * Extract unigrams and bigrams from text.
     */
    public List<String> extractTerms(String text) {
        if (text == null || text.isEmpty()) return Collections.emptyList();
        String[] words = text.toLowerCase().replaceAll("[^a-z\\s]", " ").trim().split("\\s+");
        List<String> terms = new ArrayList<>();
        List<String> validWords = new ArrayList<>();

        for (String w : words) {
            if (w.length() >= 3) {
                terms.add(w);
                validWords.add(w);
            }
        }
        // Bigrams
        for (int i = 0; i < validWords.size() - 1; i++) {
            terms.add(validWords.get(i) + "_" + validWords.get(i + 1));
        }
        return terms;
    }

    public Set<String> getKnownCategories() {
        return Collections.unmodifiableSet(categoryTermCounts.keySet());
    }

    public void clear() {
        categoryTermCounts.clear();
        categoryTotalTerms.clear();
        documentFrequency.clear();
    }
}
