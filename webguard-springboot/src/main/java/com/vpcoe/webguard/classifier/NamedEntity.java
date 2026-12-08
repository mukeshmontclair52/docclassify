package com.vpcoe.webguard.classifier;

/**
 * A named entity extracted from a document.
 */
public class NamedEntity {
    public enum EntityType {
        IBAN, ACCOUNT_NUMBER, ROUTING_NUMBER, SWIFT_BIC,
        TAX_ID_EIN, SSN, PASSPORT_NUMBER, NATIONAL_ID,
        CURRENCY_AMOUNT, DATE, MRZ_LINE,
        PHONE_NUMBER, ZIP_CODE, EMAIL
    }

    private final EntityType type;
    private final String value;
    private final int startOffset;

    public NamedEntity(EntityType type, String value, int startOffset) {
        this.type = type;
        this.value = value;
        this.startOffset = startOffset;
    }

    public EntityType getType() { return type; }
    public String getValue() { return value; }
    public int getStartOffset() { return startOffset; }

    @Override
    public String toString() {
        return type + ":" + value;
    }
}
