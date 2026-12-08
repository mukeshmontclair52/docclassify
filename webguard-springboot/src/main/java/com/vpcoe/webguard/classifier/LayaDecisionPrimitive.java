package com.vpcoe.webguard.classifier;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;

/**
 * Layer 9: Laya Multilingual Decision Primitive.
 *
 * Calls a Python FastAPI sidecar that loads the convaiinnovations/laya-multilingual
 * mmBERT-base model (322M params, 100+ languages, ~33ms latency).
 *
 * Gracefully degrades: if the sidecar is unavailable, returns an empty score map
 * so the other 8 layers continue to function normally.
 */
@Component
public class LayaDecisionPrimitive {

    private static final Logger logger = LoggerFactory.getLogger(LayaDecisionPrimitive.class);

    private static final List<String> CATEGORIES = List.of(
            "passport", "banking-statement", "w2-form", "tax-return",
            "kyc-document", "loan-application", "account-opening",
            "mortgage-application", "investment-statement", "government-id"
    );

    @Value("${laya.sidecar.url:http://localhost:8001}")
    private String sidecarUrl;

    @Value("${laya.sidecar.timeout-ms:2000}")
    private int timeoutMs;

    @Value("${laya.sidecar.enabled:true}")
    private boolean enabled;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(1000))
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    // Track availability to suppress repeated error logs
    private volatile boolean sidecarAvailable = true;

    /**
     * Score the document text against all categories via the Laya sidecar.
     * Returns an empty map if the sidecar is unavailable or disabled.
     */
    public Map<String, Double> scoreAllCategories(String rawText) {
        if (!enabled) return Collections.emptyMap();

        // Truncate to 2048 chars — Laya/mmBERT max token window
        String input = rawText.length() > 2048 ? rawText.substring(0, 2048) : rawText;

        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("text", input);
            body.put("categories", CATEGORIES);

            String json = objectMapper.writeValueAsString(body);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(sidecarUrl + "/classify"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .timeout(Duration.ofMillis(timeoutMs))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                if (!sidecarAvailable) {
                    logger.info("Laya sidecar reconnected.");
                    sidecarAvailable = true;
                }
                @SuppressWarnings("unchecked")
                Map<String, Object> result = objectMapper.readValue(response.body(), Map.class);
                @SuppressWarnings("unchecked")
                Map<String, Object> scores = (Map<String, Object>) result.get("scores");
                if (scores == null) return Collections.emptyMap();

                Map<String, Double> doubleScores = new LinkedHashMap<>();
                for (Map.Entry<String, Object> e : scores.entrySet()) {
                    doubleScores.put(e.getKey(), ((Number) e.getValue()).doubleValue());
                }
                return doubleScores;
            } else {
                logger.warn("Laya sidecar returned HTTP {}", response.statusCode());
                return Collections.emptyMap();
            }
        } catch (Exception e) {
            if (sidecarAvailable) {
                logger.warn("Laya sidecar unavailable: {}. Layer 9 will be skipped.", e.getMessage());
                sidecarAvailable = false;
            }
            return Collections.emptyMap();
        }
    }

    public boolean isSidecarAvailable() {
        return sidecarAvailable;
    }

    public boolean isEnabled() {
        return enabled;
    }
}
