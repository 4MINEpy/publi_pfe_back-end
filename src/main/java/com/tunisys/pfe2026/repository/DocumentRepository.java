package com.tunisys.pfe2026.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tunisys.pfe2026.entity.Document;
import com.tunisys.pfe2026.entity.DocumentCategory;
import com.tunisys.pfe2026.entity.User;

public interface DocumentRepository extends JpaRepository<Document, Long> {
    List<Document> findByUserAndIsArchivedFalseOrderByUploadedAtDesc(User user);
    List<Document> findByCategory(DocumentCategory category);
    List<Document> findByIsArchivedFalseOrderByUploadedAtDesc();
    List<Document> findByIsArchivedTrueOrderByUploadedAtDesc();

    /** Dedup check — same content already uploaded (active OR archived). */
    Optional<Document> findFirstByContentHash(String contentHash);
}
