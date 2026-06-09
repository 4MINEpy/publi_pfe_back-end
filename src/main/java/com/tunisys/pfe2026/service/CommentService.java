package com.tunisys.pfe2026.service;

import java.time.Instant;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tunisys.pfe2026.dto.CommentResponse;
import com.tunisys.pfe2026.dto.CreateCommentDTO;
import com.tunisys.pfe2026.dto.StudySnapshot;
import com.tunisys.pfe2026.dto.UpdateCommentDTO;
import com.tunisys.pfe2026.entity.Comment;
import com.tunisys.pfe2026.entity.Study;
import com.tunisys.pfe2026.entity.StudyStatus;
import com.tunisys.pfe2026.entity.StudyVersion;
import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.entity.UserRole;
import com.tunisys.pfe2026.event.ManagerCommentCreatedEvent;
import com.tunisys.pfe2026.exception.AccessDeniedException;
import com.tunisys.pfe2026.exception.ResourceNotFoundException;
import com.tunisys.pfe2026.repository.CommentRepository;
import com.tunisys.pfe2026.repository.StudyMemberRepository;
import com.tunisys.pfe2026.repository.StudyRepository;
import com.tunisys.pfe2026.repository.StudyVersionRepository;
import com.tunisys.pfe2026.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CommentService {

    private final CommentRepository commentRepository;
    private final StudyRepository studyRepository;
    private final StudyVersionRepository studyVersionRepository;
    private final StudyMemberRepository studyMemberRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public CommentResponse createComment(Long studyId, Long versionId, CreateCommentDTO dto, String username) {
        if (dto == null || dto.getContent() == null || dto.getContent().isBlank()) {
            throw new IllegalArgumentException("Comment content is required");
        }
        if (dto.getSectionSnapshotId() == null) {
            throw new IllegalArgumentException("sectionSnapshotId is required");
        }

        User user = requireUser(username);
        verifyGlobalManager(user);

        Study study = requireStudy(studyId);
        verifyMembership(studyId, user.getId());
        verifyStudyInReview(study);

        StudyVersion version = requireVersionInStudy(versionId, studyId);
        validateSectionSnapshot(version, dto.getSectionSnapshotId());

        Comment comment = Comment.builder()
                .content(dto.getContent().trim())
                .createdAt(Instant.now())
                .user(user)
                .studyVersion(version)
                .sectionSnapshotId(dto.getSectionSnapshotId())
                .build();

        Comment saved = commentRepository.save(comment);

        eventPublisher.publishEvent(new ManagerCommentCreatedEvent(
                study.getId(),
                version.getId(),
                saved.getSectionSnapshotId(),
                study.getTitle(),
                user.getUsername(),
                saved.getContent(),
                Instant.now()));

        return toResponse(saved, studyId);
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getComments(Long studyId, Long versionId, Long sectionSnapshotId, String username) {
        User user = requireUser(username);
        verifyMembership(studyId, user.getId());

        StudyVersion version = requireVersionInStudy(versionId, studyId);
        if (sectionSnapshotId != null) {
            validateSectionSnapshot(version, sectionSnapshotId);
            return commentRepository.findByStudyVersionIdAndSectionSnapshotIdOrderByCreatedAtAsc(versionId, sectionSnapshotId)
                    .stream()
                    .map(c -> toResponse(c, studyId))
                    .toList();
        }

        return commentRepository.findByStudyVersionIdOrderByCreatedAtAsc(versionId)
                .stream()
                .map(c -> toResponse(c, studyId))
                .toList();
    }

    @Transactional
    public CommentResponse updateComment(Long studyId, Long versionId, Long commentId, UpdateCommentDTO dto, String username) {
        if (dto == null || dto.getContent() == null || dto.getContent().isBlank()) {
            throw new IllegalArgumentException("Comment content is required");
        }

        User user = requireUser(username);
        verifyGlobalManager(user);

        Study study = requireStudy(studyId);
        verifyMembership(studyId, user.getId());
        verifyStudyInReview(study);

        requireVersionInStudy(versionId, studyId);

        Comment comment = commentRepository.findByIdAndStudyVersionId(commentId, versionId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found with id: " + commentId));

        if (!comment.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Only the comment author can edit this comment");
        }

        comment.setContent(dto.getContent().trim());
        Comment saved = commentRepository.save(comment);
        return toResponse(saved, studyId);
    }

    @Transactional
    public void deleteComment(Long studyId, Long versionId, Long commentId, String username) {
        User user = requireUser(username);
        verifyGlobalManager(user);

        Study study = requireStudy(studyId);
        verifyMembership(studyId, user.getId());
        verifyStudyInReview(study);

        requireVersionInStudy(versionId, studyId);

        Comment comment = commentRepository.findByIdAndStudyVersionId(commentId, versionId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found with id: " + commentId));

        if (!comment.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Only the comment author can delete this comment");
        }

        commentRepository.delete(comment);
    }

    private User requireUser(String username) {
        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new ResourceNotFoundException("User not found: " + username);
        }
        return user;
    }

    private Study requireStudy(Long studyId) {
        return studyRepository.findById(studyId)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + studyId));
    }

    private StudyVersion requireVersionInStudy(Long versionId, Long studyId) {
        StudyVersion version = studyVersionRepository.findById(versionId)
                .orElseThrow(() -> new ResourceNotFoundException("Version not found with id: " + versionId));
        if (!version.getStudy().getId().equals(studyId)) {
            throw new AccessDeniedException("Version does not belong to this study");
        }
        return version;
    }

    private void verifyMembership(Long studyId, Long userId) {
        boolean isMember = studyMemberRepository.existsByStudyIdAndUserId(studyId, userId);
        if (!isMember) {
            throw new AccessDeniedException("You are not a member of this study");
        }
    }

    private void verifyGlobalManager(User user) {
        if (user.getRoles() == null || !user.getRoles().contains(UserRole.MANAGER)) {
            throw new AccessDeniedException("Manager role is required");
        }
    }

    private void verifyStudyInReview(Study study) {
        if (study.isArchived() || study.getStatus() != StudyStatus.IN_REVIEW) {
            throw new AccessDeniedException("Comments are only allowed while study is in review");
        }
    }

    private void validateSectionSnapshot(StudyVersion version, Long sectionSnapshotId) {
        StudySnapshot snapshot = version.getContentSnapshot();
        if (snapshot == null || snapshot.sections() == null) {
            throw new ResourceNotFoundException("Version snapshot is empty");
        }

        boolean exists = snapshot.sections().stream().anyMatch(s -> s.id() != null && s.id().equals(sectionSnapshotId));
        if (!exists) {
            throw new ResourceNotFoundException("Section snapshot not found with id: " + sectionSnapshotId);
        }
    }

    private CommentResponse toResponse(Comment comment, Long studyId) {
        return CommentResponse.builder()
                .id(comment.getId())
                .content(comment.getContent())
                .createdAt(comment.getCreatedAt() != null ? comment.getCreatedAt().toString() : null)
                .username(comment.getUser() != null ? comment.getUser().getUsername() : null)
                .studyId(studyId)
                .versionId(comment.getStudyVersion() != null ? comment.getStudyVersion().getId() : null)
                .sectionSnapshotId(comment.getSectionSnapshotId())
                .sectionSnapshotTitle(resolveSectionSnapshotTitle(comment))
                .build();
    }

    private String resolveSectionSnapshotTitle(Comment comment) {
        if (comment.getStudyVersion() == null || comment.getSectionSnapshotId() == null) {
            return null;
        }
        StudySnapshot snapshot = comment.getStudyVersion().getContentSnapshot();
        if (snapshot == null || snapshot.sections() == null) {
            return null;
        }
        Long targetId = comment.getSectionSnapshotId();
        return snapshot.sections().stream()
                .filter(s -> s.id() != null && s.id().equals(targetId))
                .map(StudySnapshot.SectionSnapshot::title)
                .findFirst()
                .orElse(null);
    }
}