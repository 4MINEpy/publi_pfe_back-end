package com.tunisys.pfe2026.service;

import java.util.Comparator;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tunisys.pfe2026.dto.CategoryUsageResponse;
import com.tunisys.pfe2026.dto.ChunkUsageResponse;
import com.tunisys.pfe2026.dto.DocumentUsageResponse;
import com.tunisys.pfe2026.entity.Chunk;
import com.tunisys.pfe2026.repository.ChunkRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChunkAnalyticsService {

    private static final int DEFAULT_TOP_LIMIT = 5;

    private final ChunkRepository chunkRepository;

    public void recordUsage(Collection<Chunk> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            return;
        }

        chunks.stream()
                .map(Chunk::getId)
                .filter(Objects::nonNull)
                .distinct()
                .forEach(chunkRepository::incrementUsageCount);
    }

    @Transactional(readOnly = true)
    public List<ChunkUsageResponse> getTopUsedChunks(int limit) {
        int safeLimit = limit > 0 ? limit : DEFAULT_TOP_LIMIT;

        return chunkRepository.findTopUsedChunks(PageRequest.of(0, safeLimit)).stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Aggregated retrieval activity grouped by document category. Lets the admin
     * UI surface which category buckets the RAG is actually leaning on, so the
     * per-category quotas in {@link RagService} can be tuned to reality.
     */
    @Transactional(readOnly = true)
    public List<CategoryUsageResponse> getCategoryUsageBreakdown() {
        return chunkRepository.findCategoryUsageStats().stream()
                .map(row -> {
                    String category = row[0] != null ? row[0].toString() : "UNKNOWN";
                    int totalChunks = toInt(row[1]);
                    int usedChunks = toInt(row[2]);
                    long totalUsage = toLong(row[3]);
                    double percentage = totalChunks > 0
                            ? (double) usedChunks * 100.0 / totalChunks
                            : 0.0;
                    return new CategoryUsageResponse(category, totalChunks, usedChunks, totalUsage, percentage);
                })
                .toList();
    }

    private static int toInt(Object value) {
        if (value == null) return 0;
        if (value instanceof Number n) return n.intValue();
        return Integer.parseInt(value.toString());
    }

    private static long toLong(Object value) {
        if (value == null) return 0L;
        if (value instanceof Number n) return n.longValue();
        return Long.parseLong(value.toString());
    }

    @Transactional(readOnly = true)
    public List<DocumentUsageResponse> getTopUsedDocuments(int limit) {
        int safeLimit = limit > 0 ? limit : DEFAULT_TOP_LIMIT;
        Map<Long, DocumentUsageAccumulator> usageByDocument = new LinkedHashMap<>();

        chunkRepository.findAllWithDocument().forEach(chunk -> {
            if (chunk.getDocument() == null || chunk.getDocument().getId() == null) {
                return;
            }

            Long documentId = chunk.getDocument().getId();
            DocumentUsageAccumulator accumulator = usageByDocument.computeIfAbsent(
                    documentId,
                    id -> new DocumentUsageAccumulator(
                            id,
                            chunk.getDocument().getTitle() != null ? chunk.getDocument().getTitle() : "Untitled document",
                            chunk.getDocument().getCategory() != null ? chunk.getDocument().getCategory().name() : "Unknown"));

            accumulator.totalChunks++;
            if ((chunk.getUsageCount() != null ? chunk.getUsageCount() : 0) > 0) {
                accumulator.usedChunks++;
            }
        });

        return usageByDocument.values().stream()
                .map(accumulator -> new DocumentUsageResponse(
                        accumulator.documentId,
                        accumulator.documentTitle,
                        accumulator.documentCategory,
                        accumulator.totalChunks,
                        accumulator.usedChunks,
                        accumulator.totalChunks > 0
                                ? (double) accumulator.usedChunks * 100.0 / accumulator.totalChunks
                                : 0.0))
                .sorted(Comparator
                        .comparingDouble(DocumentUsageResponse::usagePercentage).reversed()
                        .thenComparing(Comparator.comparingInt(DocumentUsageResponse::usedChunks).reversed())
                        .thenComparing(Comparator.comparingInt(DocumentUsageResponse::totalChunks).reversed())
                        .thenComparing(DocumentUsageResponse::documentTitle, String.CASE_INSENSITIVE_ORDER))
                .limit(safeLimit)
                .toList();
    }

    private ChunkUsageResponse toResponse(Chunk chunk) {
        int usageCount = chunk.getUsageCount() != null ? chunk.getUsageCount() : 0;
        String documentTitle = chunk.getDocument() != null ? chunk.getDocument().getTitle() : "Unknown document";
        String documentCategory = chunk.getDocument() != null && chunk.getDocument().getCategory() != null
                ? chunk.getDocument().getCategory().name()
                : "Unknown";

        return new ChunkUsageResponse(
                chunk.getId(),
                chunk.getChunkIndex(),
                usageCount,
                chunk.getDocument() != null ? chunk.getDocument().getId() : null,
                documentTitle,
                documentCategory,
            toPreview(chunk.getContent()),
            chunk.getContent());
    }

    private String toPreview(String content) {
        if (content == null || content.isBlank()) {
            return "No preview available";
        }

        String normalized = content.replaceAll("\\s+", " ").strip();
        return normalized.length() <= 120 ? normalized : normalized.substring(0, 117) + "...";
    }

    private static final class DocumentUsageAccumulator {
        private final Long documentId;
        private final String documentTitle;
        private final String documentCategory;
        private int totalChunks;
        private int usedChunks;

        private DocumentUsageAccumulator(Long documentId, String documentTitle, String documentCategory) {
            this.documentId = documentId;
            this.documentTitle = documentTitle;
            this.documentCategory = documentCategory;
        }
    }
}