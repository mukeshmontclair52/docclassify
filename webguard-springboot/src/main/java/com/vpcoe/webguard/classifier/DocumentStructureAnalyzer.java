package com.vpcoe.webguard.classifier;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.*;

/**
 * Analyzes structural/layout features of document text.
 * These features are orthogonal to word content and extremely robust.
 */
@Component
public class DocumentStructureAnalyzer {

    private static final Pattern CURRENCY_SYMBOL = Pattern.compile("[$\u00a3\u20ac\u20b9\u00a5\u20a9]");
    private static final Pattern NUMBER_TOKEN = Pattern.compile("\\b\\d+(?:[.,]\\d+)?\\b");
    private static final Pattern FIELD_VALUE = Pattern.compile("^[A-Za-z][A-Za-z\\s]{2,30}:\\s*\\S");
    private static final Pattern BULLET = Pattern.compile("^[\\-\u2022*>]\\s+");
    private static final Pattern TABLE_ROW = Pattern.compile("(?:\\s{2,}|\\t)[\\w$\u00a3\u20ac\\-]+(?:\\s{2,}|\\t)[\\w$\u00a3\u20ac\\-]+");

    // Category structure profiles
    // Profile: [minTableScore, minNumberDensity, minFieldValueRatio, minCurrencyDensity, minAllCapsRatio]
    private static final Map<String, double[]> CATEGORY_STRUCTURE_PROFILE = new HashMap<>();

    static {
        CATEGORY_STRUCTURE_PROFILE.put("banking-statement",    new double[]{0.4, 0.15, 0.1,  0.3, 0.0});
        CATEGORY_STRUCTURE_PROFILE.put("investment-statement", new double[]{0.3, 0.20, 0.1,  0.3, 0.0});
        CATEGORY_STRUCTURE_PROFILE.put("w2-form",              new double[]{0.2, 0.10, 0.3,  0.1, 0.1});
        CATEGORY_STRUCTURE_PROFILE.put("tax-return",           new double[]{0.1, 0.10, 0.25, 0.1, 0.0});
        CATEGORY_STRUCTURE_PROFILE.put("passport",             new double[]{0.0, 0.05, 0.3,  0.0, 0.3});
        CATEGORY_STRUCTURE_PROFILE.put("government-id",        new double[]{0.0, 0.05, 0.3,  0.0, 0.2});
        CATEGORY_STRUCTURE_PROFILE.put("kyc-document",         new double[]{0.0, 0.05, 0.25, 0.0, 0.0});
        CATEGORY_STRUCTURE_PROFILE.put("loan-application",     new double[]{0.0, 0.08, 0.3,  0.1, 0.0});
        CATEGORY_STRUCTURE_PROFILE.put("mortgage-application", new double[]{0.0, 0.08, 0.3,  0.1, 0.0});
        CATEGORY_STRUCTURE_PROFILE.put("account-opening",      new double[]{0.0, 0.05, 0.25, 0.0, 0.0});
    }

    /**
     * Analyze the structural features of document text.
     */
    public StructureFeatures analyzeStructure(String text) {
        if (text == null || text.isEmpty()) {
            return new StructureFeatures(0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        }

        String[] lines = text.split("\\n");
        int lineCount = lines.length;
        int blankLines = 0;
        int allCapsLines = 0;
        int bulletLines = 0;
        int fieldValueLines = 0;
        int tableRowLines = 0;
        int currencyLines = 0;
        int totalChars = 0;
        Set<Character> currencySymbolsSeen = new HashSet<>();

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) { blankLines++; continue; }

            totalChars += trimmed.length();

            if (trimmed.equals(trimmed.toUpperCase()) && trimmed.matches(".*[A-Z].*")) {
                allCapsLines++;
            }
            if (BULLET.matcher(trimmed).find()) bulletLines++;
            if (FIELD_VALUE.matcher(trimmed).find()) fieldValueLines++;
            if (TABLE_ROW.matcher(trimmed).find()) tableRowLines++;
            if (CURRENCY_SYMBOL.matcher(trimmed).find()) {
                currencyLines++;
                Matcher cm = CURRENCY_SYMBOL.matcher(trimmed);
                while (cm.find()) currencySymbolsSeen.add(cm.group().charAt(0));
            }
        }

        int nonBlankLines = lineCount - blankLines;
        if (nonBlankLines == 0) nonBlankLines = 1;

        double avgLineLength = (double) totalChars / nonBlankLines;
        double allCapsRatio = (double) allCapsLines / nonBlankLines;
        double bulletPointRatio = (double) bulletLines / nonBlankLines;
        double fieldValueRatio = (double) fieldValueLines / nonBlankLines;
        double tableScore = Math.min(1.0, (double) tableRowLines / nonBlankLines);
        double currencyDensity = (double) currencyLines / nonBlankLines;
        double blankLineRatio = (double) blankLines / lineCount;

        // Number density: across full text
        String[] tokens = text.split("\\s+");
        int numericTokens = 0;
        for (String t : tokens) {
            if (NUMBER_TOKEN.matcher(t).matches()) numericTokens++;
        }
        double numberDensity = tokens.length > 0 ? (double) numericTokens / tokens.length : 0.0;

        return new StructureFeatures(lineCount, avgLineLength, numberDensity, currencyDensity,
                tableScore, fieldValueRatio, allCapsRatio, bulletPointRatio,
                currencySymbolsSeen.size(), blankLineRatio);
    }

    /**
     * Score the structural features against a target category.
     * Returns a score 0.0–1.0 based on how well the structure matches the category profile.
     */
    public double scoreForCategory(StructureFeatures features, String category) {
        double[] profile = CATEGORY_STRUCTURE_PROFILE.get(category);
        if (profile == null) return 0.1;

        double score = 0.0;
        double totalWeight = 0.0;

        // tableScore match
        if (features.getTableScore() >= profile[0]) {
            score += 1.0 * Math.min(features.getTableScore() / Math.max(profile[0], 0.1), 1.0);
        }
        totalWeight += 1.0;

        // numberDensity match
        if (features.getNumberDensity() >= profile[1]) {
            score += 1.0 * Math.min(features.getNumberDensity() / Math.max(profile[1], 0.05), 1.0);
        }
        totalWeight += 1.0;

        // fieldValueRatio match
        if (features.getFieldValueRatio() >= profile[2]) {
            score += 1.0;
        }
        totalWeight += 1.0;

        // currencyDensity match
        if (features.getCurrencyDensity() >= profile[3]) {
            score += 1.0;
        }
        totalWeight += 1.0;

        // allCapsRatio match
        if (features.getAllCapsRatio() >= profile[4]) {
            score += 0.5;
        }
        totalWeight += 0.5;

        return score / totalWeight;
    }

    /**
     * Score structure for all categories.
     */
    public Map<String, Double> scoreAllCategories(StructureFeatures features) {
        Map<String, Double> scores = new LinkedHashMap<>();
        for (String cat : CATEGORY_STRUCTURE_PROFILE.keySet()) {
            scores.put(cat, scoreForCategory(features, cat));
        }
        return scores;
    }
}
