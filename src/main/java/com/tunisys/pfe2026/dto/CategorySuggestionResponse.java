package com.tunisys.pfe2026.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response returned to the admin UI after "Analyze category with AI".
 *
 * Snake_case JSON keys mirror the Python classifier's wire format so the
 * Angular frontend sees a single shape end-to-end (the field names match
 * the sample in document-classifier/docs/API.md).
 *
 * `humanOverrideRequired` is always true by contract — the admin makes
 * the final choice, the API only suggests.
 */
public record CategorySuggestionResponse(
        @JsonProperty("predicted_category") String predictedCategory,
        @JsonProperty("confidence") Double confidence,
        @JsonProperty("alternatives") List<CategoryAlternative> alternatives,
        @JsonProperty("model_version") String modelVersion,
        @JsonProperty("human_override_required") Boolean humanOverrideRequired,
        @JsonProperty("latency_ms") Long latencyMs
) {}
