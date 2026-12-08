package com.vpcoe.webguard.classifier;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Layer 1 of the hybrid classifier: high-confidence pattern-based rules using regex.
 * Each rule carries a name, target category, weight, and compiled regex.
 * Score for a category = max weight of all matching rules for that category (not sum,
 * to avoid inflation from multiple similar patterns).
 */
@Component
public class PatternRuleClassifier {

    private static final List<PatternRule> RULES = Arrays.asList(

        // ---- PASSPORT (works for any country) ----
        new PatternRule("MRZ_LINE_1", "passport", 0.95,
            "[A-Z0-9<]{44}",
            "Machine Readable Zone (MRZ) line detected"),
        new PatternRule("PASSPORT_HEADER", "passport", 0.90,
            "(?i)\\b(passport|travel\\s+document|passeport|reisepass)\\b",
            "Passport document header"),
        new PatternRule("PASSPORT_NUMBER", "passport", 0.80,
            "(?i)(passport\\s*(no|number|#)[\\s:]*[A-Z0-9]{6,9})",
            "Passport number format"),
        new PatternRule("NATIONALITY_FIELD", "passport", 0.70,
            "(?i)\\b(nationality|nationalit[eé]|staatsangeh[oö]rigkeit)\\b",
            "Nationality field"),
        new PatternRule("PLACE_OF_BIRTH", "passport", 0.70,
            "(?i)place\\s+of\\s+birth",
            "Place of birth field"),

        // ---- BANK STATEMENT (any bank worldwide) ----
        new PatternRule("ROUTING_NUMBER", "banking-statement", 0.95,
            "\\b(routing|ABA|transit)\\s*(number|no|#)?[\\s:]*\\d{9}\\b",
            "US bank routing number"),
        new PatternRule("IBAN", "banking-statement", 0.95,
            "\\b[A-Z]{2}\\d{2}[A-Z0-9]{4}\\d{7}([A-Z0-9]?){0,16}\\b",
            "IBAN bank account number"),
        new PatternRule("TRANSACTION_TABLE", "banking-statement", 0.85,
            "(?i)(opening|closing|beginning|ending)\\s+balance[\\s:$£€]*[\\d,]+\\.\\d{2}",
            "Opening/closing balance transaction"),
        new PatternRule("STATEMENT_PERIOD", "banking-statement", 0.80,
            "(?i)statement\\s+(period|date|for\\s+the\\s+period)",
            "Statement period header"),
        new PatternRule("DEBIT_CREDIT", "banking-statement", 0.75,
            "(?i)(debit|credit|withdrawal|deposit)[\\s:$£€]*[\\d,]+\\.\\d{2}",
            "Debit/credit transaction line"),

        // ---- W-2 FORM ----
        new PatternRule("W2_HEADER", "w2-form", 0.98,
            "(?i)\\bW-?2\\b.*\\b(wage|tax\\s+statement)\\b",
            "W-2 form header"),
        new PatternRule("EIN_FORMAT", "w2-form", 0.90,
            "\\b\\d{2}-\\d{7}\\b",
            "Employer Identification Number (EIN) format"),
        new PatternRule("W2_BOX", "w2-form", 0.85,
            "(?i)\\bbox\\s+(1|2|3|4|5|6|12|13|14|15|16|17)\\b",
            "W-2 box number field"),
        new PatternRule("WAGES_WITHHELD", "w2-form", 0.80,
            "(?i)wages.*tips.*compensation|federal.*income.*tax.*withheld",
            "W-2 wages and withholding fields"),

        // ---- TAX RETURN (1040) ----
        new PatternRule("FORM_1040", "tax-return", 0.98,
            "(?i)\\bform\\s+1040\\b",
            "IRS Form 1040 header"),
        new PatternRule("FILING_STATUS", "tax-return", 0.85,
            "(?i)filing\\s+status.{0,50}(single|married|jointly|separately|head\\s+of\\s+household)",
            "Tax filing status"),
        new PatternRule("ADJUSTED_GROSS", "tax-return", 0.85,
            "(?i)adjusted\\s+gross\\s+income",
            "Adjusted Gross Income (AGI) field"),
        new PatternRule("STANDARD_DEDUCTION", "tax-return", 0.80,
            "(?i)standard\\s+deduction",
            "Standard deduction field"),

        // ---- KYC DOCUMENT ----
        new PatternRule("KYC_HEADER", "kyc-document", 0.95,
            "(?i)know\\s+your\\s+customer|KYC\\s+(verification|form|document)",
            "KYC header"),
        new PatternRule("AML_CHECK", "kyc-document", 0.90,
            "(?i)\\b(AML|anti.?money.?laundering)\\b",
            "AML compliance check"),
        new PatternRule("PEP_CHECK", "kyc-document", 0.90,
            "(?i)politically\\s+exposed\\s+person|\\bPEP\\b",
            "Politically Exposed Person check"),
        new PatternRule("RISK_RATING", "kyc-document", 0.80,
            "(?i)risk\\s+rating\\s*[:]?\\s*(low|medium|high)",
            "Risk rating field"),
        new PatternRule("SOURCE_OF_FUNDS", "kyc-document", 0.80,
            "(?i)source\\s+of\\s+funds",
            "Source of funds declaration"),

        // ---- LOAN APPLICATION ----
        new PatternRule("LOAN_AMOUNT", "loan-application", 0.90,
            "(?i)loan\\s+amount\\s*(requested|applied)?[\\s:$]*[\\d,]+",
            "Loan amount requested"),
        new PatternRule("DTI_RATIO", "loan-application", 0.90,
            "(?i)debt.to.income\\s+ratio|\\bDTI\\b",
            "Debt-to-income ratio"),
        new PatternRule("LOAN_PURPOSE", "loan-application", 0.80,
            "(?i)loan\\s+purpose\\s*[:].{0,50}(home|auto|personal|education|business)",
            "Loan purpose field"),
        new PatternRule("CREDIT_SCORE", "loan-application", 0.75,
            "(?i)credit\\s+score[\\s:]*[0-9]{3}",
            "Credit score field"),

        // ---- ACCOUNT OPENING ----
        new PatternRule("ACCOUNT_TYPE", "account-opening", 0.90,
            "(?i)account\\s+type[\\s:]*(checking|savings|money\\s+market|cd|certificate)",
            "Account type selection"),
        new PatternRule("INITIAL_DEPOSIT", "account-opening", 0.85,
            "(?i)initial\\s+deposit[\\s:$]*[\\d,]+",
            "Initial deposit amount"),
        new PatternRule("BENEFICIARY", "account-opening", 0.75,
            "(?i)beneficiary\\s+(name|designation)",
            "Beneficiary designation"),

        // ---- MORTGAGE APPLICATION ----
        new PatternRule("MORTGAGE_HEADER", "mortgage-application", 0.95,
            "(?i)\\b(mortgage|home\\s+loan|deed\\s+of\\s+trust)\\b.*\\b(application|agreement)\\b",
            "Mortgage application header"),
        new PatternRule("LTV_RATIO", "mortgage-application", 0.90,
            "(?i)loan.to.value\\s+ratio|\\bLTV\\b[\\s:]*\\d",
            "Loan-to-Value ratio"),
        new PatternRule("PROPERTY_ADDRESS", "mortgage-application", 0.85,
            "(?i)property\\s+(address|description|type)",
            "Property address field"),

        // ---- INVESTMENT / BROKERAGE STATEMENT ----
        new PatternRule("BROKERAGE_HEADER", "investment-statement", 0.90,
            "(?i)(brokerage|investment|portfolio|securities)\\s+(account|statement|summary)",
            "Brokerage account statement"),
        new PatternRule("PORTFOLIO_VALUE", "investment-statement", 0.85,
            "(?i)(total|portfolio|account)\\s+(value|balance)[\\s:$]*[\\d,]+",
            "Portfolio total value"),
        new PatternRule("SECURITIES", "investment-statement", 0.80,
            "(?i)\\b(stocks?|bonds?|mutual\\s+funds?|ETF|equities|securities)\\b",
            "Securities/investment holdings"),

        // ---- GOVERNMENT ID (generic) ----
        new PatternRule("NATIONAL_ID", "government-id", 0.85,
            "(?i)(national\\s+id|identity\\s+card|aadhar|aadhaar|pan\\s+card|driver.?s?\\s+licen[sc]e)",
            "National identity document"),
        new PatternRule("EXPIRY_DATE", "government-id", 0.60,
            "(?i)(expir(y|ation|es?)|valid\\s+(until|through|to))[\\s:]*\\d{1,2}[/\\-]\\d{1,2}[/\\-]\\d{2,4}",
            "Document expiry date")
    );

    /**
     * Classify text: returns a map of category -> max-weight score for all matching rules.
     */
    public Map<String, Double> classify(String text) {
        if (text == null || text.isEmpty()) return Collections.emptyMap();
        Map<String, Double> scores = new LinkedHashMap<>();
        for (PatternRule rule : RULES) {
            if (rule.pattern.matcher(text).find()) {
                scores.merge(rule.category, rule.weight, Math::max);
            }
        }
        return scores;
    }

    /**
     * Score text against all known categories (alias for classify).
     */
    public Map<String, Double> scoreAllCategories(String text) {
        return classify(text);
    }

    /**
     * Return signals matching the given category only.
     */
    public List<DocumentSignal> getSignalsForCategory(String text, String category) {
        if (text == null || text.isEmpty() || category == null) return Collections.emptyList();
        List<DocumentSignal> signals = new ArrayList<>();
        for (PatternRule rule : RULES) {
            if (!rule.category.equals(category)) continue;
            Matcher m = rule.pattern.matcher(text);
            if (m.find()) {
                String matched = m.group();
                if (matched.length() > 100) matched = matched.substring(0, 100);
                signals.add(new DocumentSignal(rule.name, rule.description, "PATTERN", rule.weight, matched));
            }
        }
        return signals;
    }

    /**
     * Return all matching signals with their details.
     */
    public List<DocumentSignal> detectSignals(String text) {
        if (text == null || text.isEmpty()) return Collections.emptyList();
        List<DocumentSignal> signals = new ArrayList<>();
        for (PatternRule rule : RULES) {
            Matcher m = rule.pattern.matcher(text);
            if (m.find()) {
                String matched = m.group();
                if (matched.length() > 100) matched = matched.substring(0, 100);
                signals.add(new DocumentSignal(rule.name, rule.description, "PATTERN", rule.weight, matched));
            }
        }
        return signals;
    }

    // ---- Inner class: rule definition ----
    public static class PatternRule {
        final String name;
        final String category;
        final double weight;
        final String description;
        final Pattern pattern;

        public PatternRule(String name, String category, double weight, String regex, String description) {
            this.name = name;
            this.category = category;
            this.weight = weight;
            this.description = description;
            this.pattern = Pattern.compile(regex, Pattern.DOTALL);
        }

        public String getName() { return name; }
        public String getCategory() { return category; }
        public double getWeight() { return weight; }
        public String getDescription() { return description; }
        public Pattern getPattern() { return pattern; }
    }
}
