package com.tunisys.pfe2026.service;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import com.tunisys.pfe2026.config.ClassifierProperties;
import com.tunisys.pfe2026.dto.CategoryAlternative;
import com.tunisys.pfe2026.dto.CategoryFeedbackRequest;
import com.tunisys.pfe2026.dto.CategorySuggestionResponse;
import org.springframework.http.HttpStatus;

/**
 * Synchronous bridge between the admin UI and the Python FastAPI
 * document-classifier sidecar.
 *
 * Design rules baked in here:
 *
 *  - The classifier ONLY suggests. The admin's final pick is the source
 *    of truth, so this service never persists a suggestion as the
 *    document's category — that happens later, from the admin's edited
 *    value, via the existing upload / save-with-chunks flow.
 *  - Failures degrade. If the Python service is down, slow, or returns
 *    a 5xx, we surface a 503 to the controller so the frontend can show
 *    "AI suggestion unavailable" and let the admin tag manually instead
 *    of blocking the upload.
 *  - Categories are passed through as strings. The Python service is
 *    the source of truth for what's available (see categories.yaml).
 *    We do NOT map back into DocumentCategory enum here because the
 *    enum will lag behind the YAML; the UI receives whatever the
 *    classifier returned.
 */
@Service
public class DocumentCategoryService {

    private static final Logger log = LoggerFactory.getLogger(DocumentCategoryService.class);

    private static final int MIN_TEXT_LEN = 20;
    private static final int MAX_TEXT_LEN = 50_000;

    private final RestClient client;
    private final ClassifierProperties props;

    public DocumentCategoryService(
            @Qualifier("classifierRestClient") RestClient client,
            ClassifierProperties props) {
        this.client = client;
        this.props = props;
    }

    /**
     * Ask the classifier to suggest a category for the given chunk text.
     *
     * @throws ResponseStatusException 400 if text is empty / too short,
     *         503 if the classifier is unreachable or returns an error.
     */
    public CategorySuggestionResponse suggest(String text, Integer topK) {
        String trimmed = text == null ? "" : text.strip();
        if (trimmed.length() < MIN_TEXT_LEN) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "text must contain at least " + MIN_TEXT_LEN + " non-whitespace characters");
        }
        if (trimmed.length() > MAX_TEXT_LEN) {
            // Classifier accepts up to 50_000 chars; trim rather than reject so
            // long pasted documents still get a useful suggestion.
            trimmed = trimmed.substring(0, MAX_TEXT_LEN);
        }
        int k = clamp(topK == null ? props.getTopK() : topK, 1, 10);

        long t0 = System.nanoTime();
        try {
            CategorySuggestionResponse body = client.post()
                    .uri("/predict")
                    .body(Map.of("text", trimmed, "top_k", k))
                    .retrieve()
                    .body(CategorySuggestionResponse.class);

            if (body == null) {
                throw classifierUnavailable("empty response body");
            }

            long latencyMs = (System.nanoTime() - t0) / 1_000_000L;
            log.info("classifier predict ok category={} confidence={} latencyMs={}",
                    body.predictedCategory(), body.confidence(), latencyMs);

            // Forward the latency we observed end-to-end (network + model) so
            // the frontend can show "took N ms" if it wants. The Python
            // service's internal latency is also logged on its side.
            return new CategorySuggestionResponse(
                    body.predictedCategory(),
                    body.confidence(),
                    body.alternatives() == null ? List.<CategoryAlternative>of() : body.alternatives(),
                    body.modelVersion(),
                    Boolean.TRUE,
                    latencyMs
            );
        } catch (RestClientResponseException e) {
            // Classifier responded but with 4xx / 5xx. 401/422 from the
            // classifier are a config bug on OUR side (bad API key, bad
            // request shape) — log loudly but still degrade for the UI.
            log.error("classifier returned {} on /predict: {}",
                    e.getStatusCode(), e.getResponseBodyAsString());
            throw classifierUnavailable("upstream classifier returned " + e.getStatusCode());
        } catch (ResourceAccessException e) {
            // Connection refused, read timeout — sidecar is down.
            log.warn("classifier unreachable: {}", e.getMessage());
            throw classifierUnavailable("classifier unreachable");
        }
    }

    /**
     * Record the admin's final category choice for later retraining.
     *
     * Fire-and-forget by design: if the classifier is down, the admin's
     * upload still succeeds, we just lose this one feedback record. The
     * caller catches and logs.
     */
    public void recordOverride(CategoryFeedbackRequest req, String adminId) {
        if (req == null || req.text() == null || req.text().isBlank()) {
            return;
        }
        if (req.predictedCategory() == null || req.chosenCategory() == null) {
            return;
        }
        String trimmed = req.text().strip();
        if (trimmed.length() < MIN_TEXT_LEN) {
            return;
        }
        if (trimmed.length() > MAX_TEXT_LEN) {
            trimmed = trimmed.substring(0, MAX_TEXT_LEN);
        }
        Map<String, Object> body = Map.of(
                "text", trimmed,
                "predicted_category", req.predictedCategory(),
                "chosen_category", req.chosenCategory(),
                "admin_id", adminId,
                "confidence", req.confidence() == null ? 0.0 : req.confidence()
        );
        try {
            client.post()
                    .uri("/feedback")
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
            log.info("classifier feedback stored adminId={} predicted={} chosen={} agree={}",
                    adminId, req.predictedCategory(), req.chosenCategory(),
                    req.predictedCategory().equalsIgnoreCase(req.chosenCategory()));
        } catch (RestClientResponseException e) {
            log.warn("classifier /feedback returned {}: {}",
                    e.getStatusCode(), e.getResponseBodyAsString());
        } catch (ResourceAccessException e) {
            log.warn("classifier /feedback unreachable: {}", e.getMessage());
        }
    }

    private static ResponseStatusException classifierUnavailable(String reason) {
        return new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "category suggestion unavailable: " + reason);
    }

    private static int clamp(int value, int lo, int hi) {
        return Math.max(lo, Math.min(hi, value));
    }
}
