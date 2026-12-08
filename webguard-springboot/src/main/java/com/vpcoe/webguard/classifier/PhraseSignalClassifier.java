package com.vpcoe.webguard.classifier;

import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Layer 2 of the hybrid classifier: phrase-level signals.
 * Phrases are more discriminative than individual words.
 * Uses simple contains() checks on lowercased text.
 * Score for a category = (number of matched phrases / total phrases for category)
 * weighted by per-phrase weights.
 */
@Component
public class PhraseSignalClassifier {

    /** Pair of (phrase, weight). */
    public static class PhraseEntry {
        final String phrase;
        final double weight;

        public PhraseEntry(String phrase, double weight) {
            this.phrase = phrase;
            this.weight = weight;
        }
    }

    // Map: category -> list of (phrase, weight) entries
    private static final Map<String, List<PhraseEntry>> PHRASES = new LinkedHashMap<>();

    static {
        PHRASES.put("passport", Arrays.asList(
            new PhraseEntry("place of birth",    0.80),
            new PhraseEntry("date of birth",     0.75),
            new PhraseEntry("date of issue",     0.75),
            new PhraseEntry("date of expiry",    0.80),
            new PhraseEntry("country of birth",  0.75),
            new PhraseEntry("personal no",       0.70),
            new PhraseEntry("country code",      0.60),
            new PhraseEntry("machine readable",  0.85)
        ));

        PHRASES.put("banking-statement", Arrays.asList(
            new PhraseEntry("opening balance",     0.85),
            new PhraseEntry("closing balance",     0.85),
            new PhraseEntry("available balance",   0.80),
            new PhraseEntry("minimum balance",     0.75),
            new PhraseEntry("account summary",     0.70),
            new PhraseEntry("transaction history", 0.80),
            new PhraseEntry("direct deposit",      0.75),
            new PhraseEntry("overdraft",           0.65),
            new PhraseEntry("account number",      0.60),
            new PhraseEntry("sort code",           0.70),
            new PhraseEntry("statement date",      0.75),
            new PhraseEntry("bank statement",      0.90)
        ));

        PHRASES.put("w2-form", Arrays.asList(
            new PhraseEntry("wages tips other compensation",   0.95),
            new PhraseEntry("social security wages",           0.90),
            new PhraseEntry("medicare wages",                  0.90),
            new PhraseEntry("federal income tax withheld",     0.90),
            new PhraseEntry("social security tax withheld",    0.85),
            new PhraseEntry("employer identification",         0.80),
            new PhraseEntry("wage and tax statement",          0.95),
            new PhraseEntry("state income tax",                0.70)
        ));

        PHRASES.put("tax-return", Arrays.asList(
            new PhraseEntry("taxable income",       0.85),
            new PhraseEntry("total tax",            0.80),
            new PhraseEntry("amount you owe",       0.85),
            new PhraseEntry("refund amount",        0.80),
            new PhraseEntry("adjusted gross income", 0.90),
            new PhraseEntry("standard deduction",   0.80),
            new PhraseEntry("child tax credit",     0.80),
            new PhraseEntry("tax year",             0.65),
            new PhraseEntry("internal revenue service", 0.85),
            new PhraseEntry("overpayment",          0.70)
        ));

        PHRASES.put("kyc-document", Arrays.asList(
            new PhraseEntry("source of funds",        0.90),
            new PhraseEntry("risk rating",            0.85),
            new PhraseEntry("politically exposed",    0.90),
            new PhraseEntry("aml check",              0.90),
            new PhraseEntry("customer identification", 0.85),
            new PhraseEntry("proof of address",       0.80),
            new PhraseEntry("beneficial owner",       0.85),
            new PhraseEntry("know your customer",     0.95),
            new PhraseEntry("due diligence",          0.80),
            new PhraseEntry("enhanced due diligence", 0.90),
            new PhraseEntry("compliance officer",     0.75),
            new PhraseEntry("sanctions screening",    0.85)
        ));

        PHRASES.put("loan-application", Arrays.asList(
            new PhraseEntry("loan amount requested", 0.90),
            new PhraseEntry("loan purpose",          0.85),
            new PhraseEntry("employment status",     0.70),
            new PhraseEntry("monthly gross income",  0.80),
            new PhraseEntry("debt to income",        0.90),
            new PhraseEntry("credit score",          0.80),
            new PhraseEntry("collateral",            0.75),
            new PhraseEntry("annual percentage rate", 0.75),
            new PhraseEntry("loan term",             0.70),
            new PhraseEntry("personal loan",         0.70),
            new PhraseEntry("repayment schedule",    0.75)
        ));

        PHRASES.put("account-opening", Arrays.asList(
            new PhraseEntry("initial deposit",          0.85),
            new PhraseEntry("account type",             0.75),
            new PhraseEntry("overdraft protection",     0.80),
            new PhraseEntry("online banking",           0.60),
            new PhraseEntry("debit card",               0.65),
            new PhraseEntry("paperless statements",     0.70),
            new PhraseEntry("savings account",          0.75),
            new PhraseEntry("checking account",         0.75),
            new PhraseEntry("account opening",          0.90),
            new PhraseEntry("signature card",           0.80)
        ));

        PHRASES.put("mortgage-application", Arrays.asList(
            new PhraseEntry("loan to value",        0.90),
            new PhraseEntry("property address",     0.85),
            new PhraseEntry("appraisal value",      0.85),
            new PhraseEntry("title insurance",      0.85),
            new PhraseEntry("homeowners insurance", 0.80),
            new PhraseEntry("escrow",               0.75),
            new PhraseEntry("mortgage application", 0.95),
            new PhraseEntry("down payment",         0.80),
            new PhraseEntry("fixed rate",           0.65),
            new PhraseEntry("adjustable rate",      0.70),
            new PhraseEntry("deed of trust",        0.85),
            new PhraseEntry("property tax",         0.70)
        ));

        PHRASES.put("investment-statement", Arrays.asList(
            new PhraseEntry("portfolio value",           0.85),
            new PhraseEntry("unrealized gain",           0.90),
            new PhraseEntry("dividend reinvestment",     0.85),
            new PhraseEntry("asset allocation",          0.85),
            new PhraseEntry("market value",              0.75),
            new PhraseEntry("cost basis",                0.80),
            new PhraseEntry("brokerage account",         0.90),
            new PhraseEntry("realized gains",            0.85),
            new PhraseEntry("mutual fund",               0.75),
            new PhraseEntry("equity holdings",           0.80),
            new PhraseEntry("fixed income",              0.70),
            new PhraseEntry("investment portfolio",      0.85)
        ));

        PHRASES.put("government-id", Arrays.asList(
            new PhraseEntry("driver license",       0.85),
            new PhraseEntry("driving licence",      0.85),
            new PhraseEntry("date of birth",        0.60),
            new PhraseEntry("license number",       0.75),
            new PhraseEntry("expiry date",          0.65),
            new PhraseEntry("eye color",            0.80),
            new PhraseEntry("eye colour",           0.80),
            new PhraseEntry("national identity",    0.85),
            new PhraseEntry("identity card",        0.85),
            new PhraseEntry("vehicle class",        0.80),
            new PhraseEntry("endorsements",         0.75),
            new PhraseEntry("restrictions",         0.65)
        ));
    }

    /**
     * Classify text: for each category, return the weighted coverage score
     * (sum of weights of matched phrases / sum of all phrase weights for the category).
     */
    public Map<String, Double> classify(String text) {
        if (text == null || text.isEmpty()) return Collections.emptyMap();
        String lower = text.toLowerCase();
        Map<String, Double> scores = new LinkedHashMap<>();

        for (Map.Entry<String, List<PhraseEntry>> entry : PHRASES.entrySet()) {
            String category = entry.getKey();
            List<PhraseEntry> phrases = entry.getValue();
            double totalWeight = phrases.stream().mapToDouble(p -> p.weight).sum();
            double matchedWeight = 0.0;
            for (PhraseEntry pe : phrases) {
                if (lower.contains(pe.phrase)) {
                    matchedWeight += pe.weight;
                }
            }
            double score = totalWeight > 0 ? matchedWeight / totalWeight : 0.0;
            if (score > 0.0) {
                scores.put(category, score);
            }
        }
        return scores;
    }

    /**
     * Score text against all categories (alias for classify).
     */
    public Map<String, Double> scoreAllCategories(String text) {
        return classify(text);
    }

    /**
     * Return phrase signals matching the given category only.
     */
    public List<DocumentSignal> getSignalsForCategory(String text, String category) {
        if (text == null || text.isEmpty() || category == null) return Collections.emptyList();
        String lower = text.toLowerCase();
        List<DocumentSignal> signals = new ArrayList<>();
        List<PhraseEntry> phrases = PHRASES.get(category);
        if (phrases == null) return signals;
        for (PhraseEntry pe : phrases) {
            if (lower.contains(pe.phrase)) {
                signals.add(new DocumentSignal(
                        pe.phrase,
                        "Phrase match: \"" + pe.phrase + "\" (" + category + ")",
                        "PHRASE",
                        pe.weight,
                        pe.phrase
                ));
            }
        }
        return signals;
    }

    /**
     * Return all matching phrase signals.
     */
    public List<DocumentSignal> detectSignals(String text) {
        if (text == null || text.isEmpty()) return Collections.emptyList();
        String lower = text.toLowerCase();
        List<DocumentSignal> signals = new ArrayList<>();

        for (Map.Entry<String, List<PhraseEntry>> entry : PHRASES.entrySet()) {
            for (PhraseEntry pe : entry.getValue()) {
                if (lower.contains(pe.phrase)) {
                    signals.add(new DocumentSignal(
                        pe.phrase,
                        "Phrase match: \"" + pe.phrase + "\" (" + entry.getKey() + ")",
                        "PHRASE",
                        pe.weight,
                        pe.phrase
                    ));
                }
            }
        }
        return signals;
    }

    /** Expose the phrase map for testing or introspection. */
    public static Map<String, List<PhraseEntry>> getPhrases() {
        return Collections.unmodifiableMap(PHRASES);
    }
}
