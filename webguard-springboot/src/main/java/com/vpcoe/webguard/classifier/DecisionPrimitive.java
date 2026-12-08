package com.vpcoe.webguard.classifier;

import java.util.Map;

/**
 * JEV-style typed decision primitive.
 * Each primitive independently evaluates a document and returns
 * a typed, structured decision — never prose.
 *
 * Inspired by TypeSafe AI's Jev "System One" model pattern:
 * multiple decision primitives evaluated in parallel over the same
 * encoded document state (DocumentContext), each returning a
 * calibrated score per category.
 */
public interface DecisionPrimitive {

    /**
     * Unique name for this primitive (used in result reporting).
     */
    String getName();

    /**
     * Layer type for this primitive.
     */
    String getLayer();

    /**
     * Weight of this primitive in the final fusion (0.0–1.0).
     */
    double getWeight();

    /**
     * Evaluate the document context and return per-category scores (0.0–1.0).
     * This method must be stateless and thread-safe.
     *
     * @param context pre-computed document context
     * @return map of category name to score
     */
    Map<String, Double> evaluate(DocumentContext context);
}
