package com.tunisys.pfe2026.dto;

/**
 * Aggregated retrieval usage for a single document category.
 * Powers the admin knowledge-base view of which categories the RAG is leaning on.
 */
public record CategoryUsageResponse(
        String category,
        int totalChunks,
        int usedChunks,
        long totalUsage,
        double usagePercentage) {
}
