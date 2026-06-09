package com.tunisys.pfe2026.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Input to POST /documents/analyze-category.
 *
 * `text` is the chunk (or concatenated chunk preview) the admin wants
 * classified. `topK` is optional and clamped server-side.
 */
public record AnalyzeCategoryRequest(
        String text,
        @JsonProperty("top_k") Integer topK
) {}
