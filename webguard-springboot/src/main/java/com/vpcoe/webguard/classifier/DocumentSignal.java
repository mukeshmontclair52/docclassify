package com.vpcoe.webguard.classifier;

/**
 * Represents a single detected signal/evidence found in a document during classification.
 */
public class DocumentSignal {

    private String name;        // e.g. "MRZ_ZONE", "EIN_FORMAT", "TRANSACTION_TABLE"
    private String description; // human-readable: "Machine Readable Zone detected"
    private String layer;       // "PATTERN", "PHRASE", "BAYESIAN"
    private double weight;      // how much this signal contributes (0.0-1.0)
    private String matchedText; // the actual text that matched (first 100 chars)

    public DocumentSignal() {}

    public DocumentSignal(String name, String description, String layer, double weight, String matchedText) {
        this.name = name;
        this.description = description;
        this.layer = layer;
        this.weight = weight;
        this.matchedText = matchedText;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getLayer() { return layer; }
    public void setLayer(String layer) { this.layer = layer; }

    public double getWeight() { return weight; }
    public void setWeight(double weight) { this.weight = weight; }

    public String getMatchedText() { return matchedText; }
    public void setMatchedText(String matchedText) { this.matchedText = matchedText; }

    @Override
    public String toString() {
        return String.format("DocumentSignal{name='%s', layer='%s', weight=%.2f}", name, layer, weight);
    }
}
