package com.tunisys.pfe2026.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Admin override capture. Sent from the frontend after the admin clicks
 * "Save" on an upload — both the predicted and chosen categories are
 * recorded so the classifier can be retrained on real corrections.
 *
 * adminId is filled in server-side from the authenticated Principal, so
 * the frontend MUST NOT supply it (any value sent is ignored).
 */
public record CategoryFeedbackRequest(
        String text,
        @JsonProperty("predicted_category") String predictedCategory,
        @JsonProperty("chosen_category") String chosenCategory,
        Double confidence
) {}
