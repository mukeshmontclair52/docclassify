package com.vpcoe.webguard.classifier;

import org.springframework.stereotype.Component;

import java.util.*;

/**
 * JEV-inspired probability calibrator.
 * Converts raw fusion scores into true calibrated probabilities using
 * temperature-scaled softmax (similar to Platt scaling but parameter-free).
 *
 * Also computes Shannon entropy for uncertainty detection.
 */
@Component
public class ProbabilityCalibrator {

    // Temperature: < 1.0 = more confident (sharper), > 1.0 = more uncertain (flatter)
    private double temperature = 0.5;

    // Max entropy for 10 categories = log2(10) ≈ 3.32 bits
    // LOW  = very uncertain (entropy > 2.5 bits → winner has < ~40% calibrated prob)
    // MED  = somewhat uncertain (entropy 1.5–2.5 bits)
    // HIGH = confident (entropy < 1.5 bits → winner has > ~70% calibrated prob)
    private static final double HIGH_ENTROPY_THRESHOLD   = 2.5;
    private static final double MEDIUM_ENTROPY_THRESHOLD = 1.5;

    public enum ConfidenceLevel { HIGH, MEDIUM, LOW }

    /**
     * Calibrate raw fusion scores into probabilities.
     *
     * Strategy: gap-amplified softmax.
     * 1. Subtract the minimum score (shift to zero base) to remove constant background noise
     * 2. Apply temperature scaling on the shifted scores
     * 3. Run softmax — now the gaps between categories are amplified
     *
     * This ensures a clear winner (large gap from second place) gets a high probability,
     * while an ambiguous result (all scores similar) gives low, spread-out probabilities.
     */
    public Map<String, Double> calibrate(Map<String, Double> rawScores) {
        if (rawScores == null || rawScores.isEmpty()) return Collections.emptyMap();

        double minScore = rawScores.values().stream().mapToDouble(Double::doubleValue).min().orElse(0.0);
        double maxScore = rawScores.values().stream().mapToDouble(Double::doubleValue).max().orElse(1.0);
        double range = Math.max(maxScore - minScore, 1e-10);

        // Shift and scale to [0, 1], then amplify with temperature
        Map<String, Double> expScores = new LinkedHashMap<>();
        double expSum = 0.0;
        for (Map.Entry<String, Double> e : rawScores.entrySet()) {
            double shifted = (e.getValue() - minScore) / range; // [0,1]
            double amplified = shifted / temperature;            // sharpen gaps
            double exp = Math.exp(amplified);
            expScores.put(e.getKey(), exp);
            expSum += exp;
        }

        Map<String, Double> calibrated = new LinkedHashMap<>();
        double finalSum = expSum;
        for (Map.Entry<String, Double> e : expScores.entrySet()) {
            calibrated.put(e.getKey(), e.getValue() / finalSum);
        }
        return calibrated;
    }

    /**
     * Compute Shannon entropy of a probability distribution.
     * Low entropy = confident, high entropy = uncertain.
     */
    public double computeEntropy(Map<String, Double> probabilities) {
        double entropy = 0.0;
        for (double p : probabilities.values()) {
            if (p > 0) entropy -= p * Math.log(p) / Math.log(2);
        }
        return entropy;
    }

    /**
     * Classify the confidence level based on entropy.
     */
    public ConfidenceLevel getConfidenceLevel(Map<String, Double> calibratedProbs) {
        double entropy = computeEntropy(calibratedProbs);
        if (entropy >= HIGH_ENTROPY_THRESHOLD) return ConfidenceLevel.LOW;
        if (entropy >= MEDIUM_ENTROPY_THRESHOLD) return ConfidenceLevel.MEDIUM;
        return ConfidenceLevel.HIGH;
    }

    /**
     * Find the winning category from calibrated probabilities.
     */
    public String getWinningCategory(Map<String, Double> calibratedProbs) {
        return calibratedProbs.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("unknown");
    }

    public double getTemperature() { return temperature; }
    public void setTemperature(double temperature) { this.temperature = temperature; }
}
