package com.tunisys.pfe2026.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tunisys.pfe2026.entity.Comment;

public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findByStudyVersionIdOrderByCreatedAtAsc(Long versionId);

    List<Comment> findByStudyVersionIdAndSectionSnapshotIdOrderByCreatedAtAsc(Long versionId, Long sectionSnapshotId);

    Optional<Comment> findByIdAndStudyVersionId(Long id, Long versionId);
}