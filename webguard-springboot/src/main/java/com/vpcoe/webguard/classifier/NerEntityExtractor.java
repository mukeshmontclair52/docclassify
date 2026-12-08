package com.vpcoe.webguard.classifier;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.*;

/**
 * Named Entity Recognizer for financial/identity documents.
 * Extracts typed entities and maps them to document categories.
 */
@Component
public class NerEntityExtractor {

    // Category-to-entity-weight mappings: entity type -> (category -> boost weight)
    private static final Map<NamedEntity.EntityType, Map<String, Double>> ENTITY_CATEGORY_WEIGHTS = new HashMap<>();

    static {
        Map<String, Double> ibanWeights = new HashMap<>();
        ibanWeights.put("banking-statement", 0.95);
        ibanWeights.put("account-opening", 0.80);
        ibanWeights.put("mortgage-application", 0.70);
        ENTITY_CATEGORY_WEIGHTS.put(NamedEntity.EntityType.IBAN, ibanWeights);

        Map<String, Double> routingWeights = new HashMap<>();
        routingWeights.put("banking-statement", 0.90);
        routingWeights.put("account-opening", 0.85);
        routingWeights.put("w2-form", 0.60);
        ENTITY_CATEGORY_WEIGHTS.put(NamedEntity.EntityType.ROUTING_NUMBER, routingWeights);

        Map<String, Double> swiftWeights = new HashMap<>();
        swiftWeights.put("banking-statement", 0.90);
        swiftWeights.put("account-opening", 0.80);
        ENTITY_CATEGORY_WEIGHTS.put(NamedEntity.EntityType.SWIFT_BIC, swiftWeights);

        Map<String, Double> einWeights = new HashMap<>();
        einWeights.put("w2-form", 0.95);
        einWeights.put("tax-return", 0.90);
        ENTITY_CATEGORY_WEIGHTS.put(NamedEntity.EntityType.TAX_ID_EIN, einWeights);

        Map<String, Double> ssnWeights = new HashMap<>();
        ssnWeights.put("w2-form", 0.90);
        ssnWeights.put("tax-return", 0.85);
        ssnWeights.put("loan-application", 0.60);
        ENTITY_CATEGORY_WEIGHTS.put(NamedEntity.EntityType.SSN, ssnWeights);

        Map<String, Double> passportWeights = new HashMap<>();
        passportWeights.put("passport", 0.95);
        passportWeights.put("kyc-document", 0.70);
        passportWeights.put("account-opening", 0.50);
        ENTITY_CATEGORY_WEIGHTS.put(NamedEntity.EntityType.PASSPORT_NUMBER, passportWeights);

        Map<String, Double> mrzWeights = new HashMap<>();
        mrzWeights.put("passport", 0.99);
        mrzWeights.put("government-id", 0.85);
        ENTITY_CATEGORY_WEIGHTS.put(NamedEntity.EntityType.MRZ_LINE, mrzWeights);

        Map<String, Double> nationalIdWeights = new HashMap<>();
        nationalIdWeights.put("government-id", 0.90);
        nationalIdWeights.put("kyc-document", 0.75);
        nationalIdWeights.put("passport", 0.60);
        ENTITY_CATEGORY_WEIGHTS.put(NamedEntity.EntityType.NATIONAL_ID, nationalIdWeights);

        Map<String, Double> currencyWeights = new HashMap<>();
        currencyWeights.put("banking-statement", 0.70);
        currencyWeights.put("investment-statement", 0.70);
        currencyWeights.put("mortgage-application", 0.60);
        currencyWeights.put("loan-application", 0.55);
        ENTITY_CATEGORY_WEIGHTS.put(NamedEntity.EntityType.CURRENCY_AMOUNT, currencyWeights);

        Map<String, Double> accountWeights = new HashMap<>();
        accountWeights.put("banking-statement", 0.80);
        accountWeights.put("account-opening", 0.80);
        accountWeights.put("investment-statement", 0.65);
        ENTITY_CATEGORY_WEIGHTS.put(NamedEntity.EntityType.ACCOUNT_NUMBER, accountWeights);
    }

    // Compiled regex patterns
    private static final Pattern IBAN = Pattern.compile("\\b[A-Z]{2}\\d{2}[A-Z0-9]{11,30}\\b");
    private static final Pattern ROUTING = Pattern.compile("\\b(routing|ABA)[^0-9]*([0-9]{9})\\b", Pattern.CASE_INSENSITIVE);
    // SWIFT/BIC requires context keyword to avoid matching MRZ lines
    private static final Pattern SWIFT = Pattern.compile("(?i)(?:swift|bic|bank\\s*code)[:\\s]*([A-Z]{4}[A-Z]{2}[A-Z0-9]{2}(?:[A-Z0-9]{3})?)\\b");
    private static final Pattern EIN = Pattern.compile("\\b\\d{2}-\\d{7}\\b");
    private static final Pattern SSN = Pattern.compile("\\b\\d{3}-\\d{2}-\\d{4}\\b");
    // Passport: letter(s) followed by 6-9 digits
    private static final Pattern PASSPORT_NO = Pattern.compile("(?i)(?:passport\\s*(?:no|number|#)[:\\s]*|\\bpassport\\s+)([A-Z]{1,2}\\d{6,9})\\b");
    // MRZ: lines of the form P<COUNTRY...
    private static final Pattern MRZ1 = Pattern.compile("[P][<A-Z][A-Z]{3}[A-Z<]{39}");
    private static final Pattern MRZ2 = Pattern.compile("[A-Z0-9<]{9}[0-9][A-Z]{3}[0-9]{7}[MFX<][0-9]{7}[A-Z0-9<]{14}[0-9]");
    // National ID / Driver's license style
    private static final Pattern NATIONAL_ID = Pattern.compile("(?i)(?:id\\s*(?:no|number|#|card)[:\\s]*)([A-Z0-9]{6,20})");
    // Currency amounts: $1,234.56 or £1234 or €1,234
    private static final Pattern CURRENCY = Pattern.compile("[$\u00a3\u20ac\u20b9\u00a5\u20a9]\\s*\\d{1,3}(?:[,.]\\d{3})*(?:\\.\\d{1,2})?");
    // Account number: typically 8-17 digits, often after "account"
    private static final Pattern ACCOUNT_NO = Pattern.compile("(?i)(?:account\\s*(?:no|number|#)[:\\s]*)([0-9]{6,17})");

    /**
     * Extract all named entities from document text.
     */
    public List<NamedEntity> extractEntities(String text) {
        List<NamedEntity> entities = new ArrayList<>();
        if (text == null || text.isEmpty()) return entities;

        findAll(IBAN, text, NamedEntity.EntityType.IBAN, entities, 0);
        findAll(ROUTING, text, NamedEntity.EntityType.ROUTING_NUMBER, entities, 2);
        findAll(SWIFT, text, NamedEntity.EntityType.SWIFT_BIC, entities, 1);
        findAll(EIN, text, NamedEntity.EntityType.TAX_ID_EIN, entities, 0);
        findAll(SSN, text, NamedEntity.EntityType.SSN, entities, 0);
        findAll(PASSPORT_NO, text, NamedEntity.EntityType.PASSPORT_NUMBER, entities, 1);
        findAll(MRZ1, text, NamedEntity.EntityType.MRZ_LINE, entities, 0);
        findAll(MRZ2, text, NamedEntity.EntityType.MRZ_LINE, entities, 0);
        findAll(NATIONAL_ID, text, NamedEntity.EntityType.NATIONAL_ID, entities, 1);
        findAllCurrency(text, entities);
        findAll(ACCOUNT_NO, text, NamedEntity.EntityType.ACCOUNT_NUMBER, entities, 1);

        return entities;
    }

    private void findAll(Pattern pattern, String text, NamedEntity.EntityType type,
                         List<NamedEntity> results, int group) {
        Matcher m = pattern.matcher(text);
        while (m.find()) {
            String val = group > 0 && m.groupCount() >= group ? m.group(group) : m.group();
            if (val != null && !val.isBlank()) {
                results.add(new NamedEntity(type, val.trim(), m.start()));
            }
        }
    }

    private void findAllCurrency(String text, List<NamedEntity> results) {
        Matcher m = CURRENCY.matcher(text);
        int count = 0;
        while (m.find() && count < 20) { // cap to avoid noise
            results.add(new NamedEntity(NamedEntity.EntityType.CURRENCY_AMOUNT, m.group(), m.start()));
            count++;
        }
    }

    /**
     * Score a set of extracted entities against a target category.
     * Returns 0.0–1.0 (max entity weight for the category).
     */
    public double scoreForCategory(List<NamedEntity> entities, String category) {
        if (entities == null || entities.isEmpty()) return 0.0;
        double maxScore = 0.0;
        for (NamedEntity entity : entities) {
            Map<String, Double> weights = ENTITY_CATEGORY_WEIGHTS.get(entity.getType());
            if (weights != null) {
                double w = weights.getOrDefault(category, 0.0);
                if (w > maxScore) maxScore = w;
            }
        }
        return maxScore;
    }

    /**
     * Score entities for all known categories.
     */
    public Map<String, Double> scoreAllCategories(List<NamedEntity> entities, Set<String> categories) {
        Map<String, Double> scores = new LinkedHashMap<>();
        for (String cat : categories) {
            scores.put(cat, scoreForCategory(entities, cat));
        }
        return scores;
    }
}
