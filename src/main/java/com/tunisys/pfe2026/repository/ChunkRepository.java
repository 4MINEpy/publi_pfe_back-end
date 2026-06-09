package com.tunisys.pfe2026.repository;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.tunisys.pfe2026.entity.Chunk;

public interface ChunkRepository extends JpaRepository<Chunk, Long> {

        @Query("select c from Chunk c join fetch c.document d where d.isArchived = false")
        List<Chunk> findAllWithDocument();

        @Modifying
        @Transactional
        @Query("update Chunk c set c.usageCount = coalesce(c.usageCount, 0) + 1 where c.id = :id")
        void incrementUsageCount(@Param("id") Long id);

        @Query("select c from Chunk c join c.document d where d.isArchived = false order by coalesce(c.usageCount, 0) desc, c.id desc")
        List<Chunk> findTopUsedChunks(Pageable pageable);

    @Query(value = "SELECT c.* FROM chunks c JOIN documents d ON c.document_id = d.id " +
            "WHERE d.is_archived = false " +
            "ORDER BY c.embedding <=> CAST(:queryEmbedding AS vector) LIMIT :limit",
            nativeQuery = true)
    List<Chunk> findSimilarChunks(@Param("queryEmbedding") String queryEmbedding,
                                  @Param("limit") int limit);

    @Query(value = "SELECT c.* FROM chunks c JOIN documents d ON c.document_id = d.id " +
            "WHERE d.category = :category " +
            "AND d.is_archived = false " +
            "ORDER BY c.embedding <=> CAST(:queryEmbedding AS vector) LIMIT :limit",
            nativeQuery = true)
    List<Chunk> findSimilarChunksByCategory(@Param("queryEmbedding") String queryEmbedding,
                                            @Param("category") String category,
                                            @Param("limit") int limit);

    /**
     * Multi-category retrieval — used by the category-quota retrieval strategy.
     * Returns the {@code limit} closest chunks restricted to {@code categories}.
     */
    @Query(value = "SELECT c.* FROM chunks c JOIN documents d ON c.document_id = d.id " +
            "WHERE d.category IN (:categories) " +
            "AND d.is_archived = false " +
            "ORDER BY c.embedding <=> CAST(:queryEmbedding AS vector) LIMIT :limit",
            nativeQuery = true)
    List<Chunk> findSimilarChunksByCategories(@Param("queryEmbedding") String queryEmbedding,
                                              @Param("categories") List<String> categories,
                                              @Param("limit") int limit);

    /**
     * Smallest cosine distance between the query embedding and any non-archived chunk.
     * Returns {@code null} when the chunks table is empty so callers can treat it as
     * "no knowledge available".
     */
    @Query(value = "SELECT MIN(c.embedding <=> CAST(:queryEmbedding AS vector)) " +
            "FROM chunks c JOIN documents d ON c.document_id = d.id " +
            "WHERE d.is_archived = false",
            nativeQuery = true)
    Double findMinDistance(@Param("queryEmbedding") String queryEmbedding);

    /**
     * Aggregated usage stats per document category.
     * Row shape: [category, totalChunks, usedChunks, totalUsage]
     */
    @Query(value = "SELECT COALESCE(d.category, 'UNKNOWN') AS category, " +
            "COUNT(c.id) AS total_chunks, " +
            "SUM(CASE WHEN COALESCE(c.usage_count, 0) > 0 THEN 1 ELSE 0 END) AS used_chunks, " +
            "COALESCE(SUM(c.usage_count), 0) AS total_usage " +
            "FROM chunks c JOIN documents d ON c.document_id = d.id " +
            "WHERE d.is_archived = false " +
            "GROUP BY d.category " +
            "ORDER BY total_usage DESC",
            nativeQuery = true)
    List<Object[]> findCategoryUsageStats();
}
