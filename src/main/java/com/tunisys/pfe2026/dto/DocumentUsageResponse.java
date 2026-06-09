package com.tunisys.pfe2026.dto;

public record DocumentUsageResponse(
        Long documentId,
        String documentTitle,
        String documentCategory,
        Integer totalChunks,
        Integer usedChunks,
        Double usagePercentage) {
}