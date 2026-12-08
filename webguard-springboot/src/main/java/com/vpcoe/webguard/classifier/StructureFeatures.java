package com.vpcoe.webguard.classifier;

/**
 * Structural/layout features of a document extracted from text.
 */
public class StructureFeatures {
    private final int lineCount;
    private final double avgLineLength;
    private final double numberDensity;      // ratio of tokens that are numeric
    private final double currencyDensity;    // ratio of lines with currency symbols
    private final double tableScore;         // likelihood of tabular data (0-1)
    private final double fieldValueRatio;    // "Label: Value" pattern density
    private final double allCapsRatio;       // ratio of all-caps lines
    private final double bulletPointRatio;   // ratio of lines starting with bullet/dash
    private final int uniqueCurrencySymbols; // count of distinct currency symbols ($,£,€,₹,¥)
    private final double blankLineRatio;     // ratio of blank lines (layout indicator)

    public StructureFeatures(int lineCount, double avgLineLength, double numberDensity,
                              double currencyDensity, double tableScore, double fieldValueRatio,
                              double allCapsRatio, double bulletPointRatio,
                              int uniqueCurrencySymbols, double blankLineRatio) {
        this.lineCount = lineCount;
        this.avgLineLength = avgLineLength;
        this.numberDensity = numberDensity;
        this.currencyDensity = currencyDensity;
        this.tableScore = tableScore;
        this.fieldValueRatio = fieldValueRatio;
        this.allCapsRatio = allCapsRatio;
        this.bulletPointRatio = bulletPointRatio;
        this.uniqueCurrencySymbols = uniqueCurrencySymbols;
        this.blankLineRatio = blankLineRatio;
    }

    public int getLineCount() { return lineCount; }
    public double getAvgLineLength() { return avgLineLength; }
    public double getNumberDensity() { return numberDensity; }
    public double getCurrencyDensity() { return currencyDensity; }
    public double getTableScore() { return tableScore; }
    public double getFieldValueRatio() { return fieldValueRatio; }
    public double getAllCapsRatio() { return allCapsRatio; }
    public double getBulletPointRatio() { return bulletPointRatio; }
    public int getUniqueCurrencySymbols() { return uniqueCurrencySymbols; }
    public double getBlankLineRatio() { return blankLineRatio; }

    @Override
    public String toString() {
        return String.format("Structure{lines=%d, numDensity=%.2f, tableScore=%.2f, fieldVal=%.2f}",
                lineCount, numberDensity, tableScore, fieldValueRatio);
    }
}
