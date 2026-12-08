package com.vpcoe.webguard.classifier;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Co-occurrence based scoring.
 * Builds a co-occurrence matrix per category: when two words appear in the same
 * document window, their association in that category is strengthened.
 * During classification, if word pairs from the document frequently co-occur in
 * a category, that category's score is boosted.
 */
@Component
public class CooccurrenceScorer {

    private static final int WINDOW_SIZE = 5;
    private static final int MAX_PAIRS_PER_DOC = 500;

    // categoryName -> (word_pair_key -> count)
    private final Map<String, Map<String, Integer>> categoryCooccurrence = new ConcurrentHashMap<>();
    // categoryName -> total pair count (for normalization)
    private final Map<String, Integer> categoryPairCounts = new ConcurrentHashMap<>();

    /**
     * Train the co-occurrence model on a category's document.
     */
    public void train(String categoryName, String text) {
        List<String> words = tokenize(text);
        if (words.size() < 2) return;

        Map<String, Integer> pairCounts = categoryCooccurrence.computeIfAbsent(categoryName, k -> new ConcurrentHashMap<>());
        int pairsAdded = 0;

        for (int i = 0; i < words.size() && pairsAdded < MAX_PAIRS_PER_DOC; i++) {
            int windowEnd = Math.min(i + WINDOW_SIZE, words.size());
            for (int j = i + 1; j < windowEnd; j++) {
                String w1 = words.get(i);
                String w2 = words.get(j);
                if (!w1.equals(w2)) {
                    // Canonical ordering to avoid duplicate pair keys
                    String key = w1.compareTo(w2) < 0 ? w1 + "|" + w2 : w2 + "|" + w1;
                    pairCounts.merge(key, 1, Integer::sum);
                    pairsAdded++;
                }
            }
        }
        categoryPairCounts.merge(categoryName, pairsAdded, Integer::sum);
    }

    /**
     * Score the given text against a category based on co-occurrence patterns.
     * Returns 0.0–1.0.
     */
    public double scoreForCategory(String text, String categoryName) {
        List<String> words = tokenize(text);
        if (words.size() < 2) return 0.0;

        Map<String, Integer> pairCounts = categoryCooccurrence.get(categoryName);
        if (pairCounts == null || pairCounts.isEmpty()) return 0.0;

        int totalPairsInCategory = Math.max(categoryPairCounts.getOrDefault(categoryName, 1), 1);

        // Build word pairs from document (within window)
        Set<String> docPairs = new HashSet<>();
        for (int i = 0; i < words.size(); i++) {
            int windowEnd = Math.min(i + WINDOW_SIZE, words.size());
            for (int j = i + 1; j < windowEnd; j++) {
                String w1 = words.get(i), w2 = words.get(j);
                if (!w1.equals(w2)) {
                    String key = w1.compareTo(w2) < 0 ? w1 + "|" + w2 : w2 + "|" + w1;
                    docPairs.add(key);
                }
            }
        }
        if (docPairs.isEmpty()) return 0.0;

        // Weighted score: sum of pair counts in category for doc's pairs
        double totalMatchWeight = 0.0;
        for (String pair : docPairs) {
            int count = pairCounts.getOrDefault(pair, 0);
            if (count > 0) {
                totalMatchWeight += Math.log(1.0 + count);
            }
        }

        // Normalize by expected pair count in category
        double maxPossible = Math.log(1.0 + totalPairsInCategory / Math.max(docPairs.size(), 1));
        return Math.min(1.0, totalMatchWeight / Math.max(maxPossible * docPairs.size(), 1.0));
    }

    /**
     * Score text against all categories.
     */
    public Map<String, Double> scoreAllCategories(String text) {
        Map<String, Double> scores = new LinkedHashMap<>();
        for (String cat : categoryCooccurrence.keySet()) {
            scores.put(cat, scoreForCategory(text, cat));
        }
        return scores;
    }

    private List<String> tokenize(String text) {
        if (text == null || text.isEmpty()) return Collections.emptyList();
        String[] words = text.toLowerCase().replaceAll("[^a-z\\s]", " ").trim().split("\\s+");
        List<String> result = new ArrayList<>();
        for (String w : words) {
            if (w.length() >= 3) result.add(w);
        }
        return result;
    }

    public void clear() {
        categoryCooccurrence.clear();
        categoryPairCounts.clear();
    }
}
