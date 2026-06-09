package com.tunisys.pfe2026.entity;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonBackReference;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(
    name = "documents",
    indexes = {
        // Lookup by content hash drives the dedup check on upload —
        // a non-indexed scan would degrade as the corpus grows.
        @jakarta.persistence.Index(name = "idx_documents_content_hash", columnList = "contentHash")
    }
)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Document {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column
    private String title;
    @Column
    private String filePath;
    @Column
    private String fileType;
    @Column(columnDefinition = "TEXT")
    private String rawText;
    @Enumerated(EnumType.STRING)
    @Column
    private DocumentCategory category;
    @Column
    private Instant uploadedAt;
    @Builder.Default
    @Column
    private Boolean isArchived = false;
    /**
     * SHA-256 of the extracted text, lowercase hex. Used to detect
     * duplicate uploads (RAG-poisoning guardrail). Nullable on legacy
     * rows uploaded before this column existed.
     */
    @Column(length = 64)
    private String contentHash;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @JsonBackReference
    private User user;

    @OneToMany(mappedBy = "document", cascade = CascadeType.REMOVE, orphanRemoval = true)
    @JsonBackReference
    private List<Chunk> chunks;
}
