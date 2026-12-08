package com.vpcoe.webguard.filter;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Set;

/**
 * Removes common English stop words from text.
 * Stop words are loaded from classpath:/categories/StopWordList.wg
 */
@Component
public class StopWordRemover {

    private static final Logger logger = LoggerFactory.getLogger(StopWordRemover.class);
    private static final String STOP_WORD_FILE = "categories/StopWordList.wg";

    private final Set<String> stopWords = new HashSet<>();

    @PostConstruct
    public void init() {
        loadStopWords();
    }

    private void loadStopWords() {
        try {
            ClassPathResource resource = new ClassPathResource(STOP_WORD_FILE);
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(resource.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String word = line.trim().toLowerCase();
                    if (!word.isEmpty() && !word.startsWith("#")) {
                        stopWords.add(word);
                    }
                }
            }
            logger.info("Loaded {} stop words from {}", stopWords.size(), STOP_WORD_FILE);
        } catch (Exception e) {
            logger.warn("Could not load stop word file: {}. Using empty stop word list.", e.getMessage());
            loadDefaultStopWords();
        }
    }

    private void loadDefaultStopWords() {
        String[] defaults = {
            "a", "an", "the", "and", "or", "but", "in", "on", "at", "to", "for",
            "of", "with", "by", "from", "is", "are", "was", "were", "be", "been",
            "being", "have", "has", "had", "do", "does", "did", "will", "would",
            "could", "should", "may", "might", "shall", "can", "not", "this",
            "that", "these", "those", "it", "its", "i", "you", "he", "she", "we",
            "they", "me", "him", "her", "us", "them", "my", "your", "his", "our",
            "their", "what", "which", "who", "whom", "how", "when", "where", "why"
        };
        for (String word : defaults) {
            stopWords.add(word);
        }
    }

    /**
     * Remove stop words from the given text.
     * Returns the text with stop words removed.
     */
    public String removeStopWords(String text) {
        if (text == null || text.isEmpty()) return text;

        StringBuilder result = new StringBuilder();
        String[] words = text.toLowerCase().split("\\s+");

        for (String word : words) {
            // Clean punctuation from word for comparison
            String cleaned = word.replaceAll("[^a-zA-Z]", "").toLowerCase();
            if (!cleaned.isEmpty() && !stopWords.contains(cleaned)) {
                if (result.length() > 0) {
                    result.append(" ");
                }
                result.append(cleaned);
            }
        }
        return result.toString();
    }

    public Set<String> getStopWords() {
        return new HashSet<>(stopWords);
    }

    public boolean isStopWord(String word) {
        return stopWords.contains(word.toLowerCase().trim());
    }
}
