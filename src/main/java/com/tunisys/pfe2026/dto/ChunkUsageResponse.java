package com.tunisys.pfe2026.dto;

public record ChunkUsageResponse(
        Long chunkId,
        Integer chunkIndex,
        Integer usageCount,
        Long documentId,
        String documentTitle,
        String documentCategory,
        String contentPreview,
        String content) {
}