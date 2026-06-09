package com.tunisys.pfe2026.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.ApplicationEventPublisher;

import com.tunisys.pfe2026.dto.CreateSectionDTO;
import com.tunisys.pfe2026.dto.CreateStudyDTO;
import com.tunisys.pfe2026.dto.SectionResponse;
import com.tunisys.pfe2026.dto.StudyResponse;
import com.tunisys.pfe2026.dto.StudySnapshot;
import com.tunisys.pfe2026.dto.StudyVersionResponse;
import com.tunisys.pfe2026.dto.SubmitStudyDTO;
import com.tunisys.pfe2026.dto.TemplateResponse;
import com.tunisys.pfe2026.dto.UpdateStudyDTO;
import com.tunisys.pfe2026.entity.Section;
import com.tunisys.pfe2026.entity.Study;
import com.tunisys.pfe2026.dto.StudyMemberResponse;
import com.tunisys.pfe2026.entity.StudyMember;
import com.tunisys.pfe2026.entity.StudyMemberRole;
import com.tunisys.pfe2026.entity.StudyStatus;
import com.tunisys.pfe2026.entity.StudyTemplate;
import com.tunisys.pfe2026.entity.StudyVersion;
import com.tunisys.pfe2026.entity.VersionReviewStatus;
import com.tunisys.pfe2026.entity.Template;
import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.entity.UserRole;
import com.tunisys.pfe2026.event.StudySubmittedEvent;
import com.tunisys.pfe2026.event.StudyReviewDecisionEvent;
import com.tunisys.pfe2026.exception.AccessDeniedException;
import com.tunisys.pfe2026.exception.ResourceNotFoundException;
import com.tunisys.pfe2026.repository.StudyRepository;
import com.tunisys.pfe2026.repository.StudyMemberRepository;
import com.tunisys.pfe2026.repository.StudyVersionRepository;
import com.tunisys.pfe2026.repository.TemplateRepository;
import com.tunisys.pfe2026.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class StudyService {

    private final StudyRepository studyRepository;
    private final StudyMemberRepository studyMemberRepository;
    private final StudyVersionRepository studyVersionRepository;
    private final UserRepository userRepository;
    private final TemplateRepository templateRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public StudyResponse createStudy(CreateStudyDTO dto, String username) {
        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new ResourceNotFoundException("User not found: " + username);
        }

        Study study = Study.builder()
                .title(dto.getTitle())
                .objectives(dto.getObjectives())
                .technologies(dto.getTechnologies())
                .constraints(dto.getConstraints())
                .stakeholders(dto.getStakeholders())
                .status(StudyStatus.DRAFT)
                .user(user)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .isArchived(false)
                .sections(new ArrayList<>())
                .studyTemplates(new ArrayList<>())
                .build();

        // Create sections from the DTO
        if (dto.getSections() != null) {
            for (CreateSectionDTO sectionDTO : dto.getSections()) {
                Section section = Section.builder()
                        .title(sectionDTO.getTitle())
                        .content(sectionDTO.getContent())
                        .orderNumber(sectionDTO.getOrderNumber())
                        .templateName(sectionDTO.getTemplateName())
                        .isGeneratedByAI(sectionDTO.getIsGeneratedByAI() != null && sectionDTO.getIsGeneratedByAI())
                        .createdAt(Instant.now())
                        .updatedAt(Instant.now())
                        .study(study)
                        .build();
                study.getSections().add(section);
            }
        }

        Study saved = studyRepository.save(study);

        // Ensure creator is always a study member so owner-level workflows
        // that rely on membership checks (e.g. section editing locks) work.
        StudyMember ownerMember = StudyMember.builder()
            .study(saved)
            .user(user)
            .role(StudyMemberRole.ENGINEER)
            .addedAt(Instant.now())
            .addedBy(user)
            .build();
        studyMemberRepository.save(ownerMember);

        // Attach templates via StudyTemplate junction
        if (dto.getTemplateIds() != null) {
            int order = 1;
            for (Long templateId : dto.getTemplateIds()) {
                Template template = templateRepository.findById(templateId)
                        .orElseThrow(() -> new ResourceNotFoundException("Template not found with id: " + templateId));
                StudyTemplate st = StudyTemplate.builder()
                        .study(saved)
                        .template(template)
                        .orderNumber(order++)
                        .addedAt(Instant.now())
                        .build();
                saved.getStudyTemplates().add(st);
            }
            saved = studyRepository.save(saved);
        }

        // Create initial version 1.0 on study creation
        createInitialVersion(saved, user);

        return toResponse(saved);
    }

    private void createInitialVersion(Study study, User user) {
        StudySnapshot snapshot = createStudySnapshot(study);

        // Create v1.0 frozen (AI baseline)
        StudyVersion frozenVersion = StudyVersion.builder()
                .majorVersion(1)
                .minorVersion(0)
                .changesSummary("Initial version")
                .createdAt(Instant.now())
                .isDraft(false)
                .contentSnapshot(snapshot)
                .study(study)
                .createdBy(user)
                .build();
        studyVersionRepository.save(frozenVersion);

        // Create v1.1 draft immediately
        StudyVersion draftVersion = StudyVersion.builder()
                .majorVersion(1)
                .minorVersion(1)
                .changesSummary(null)
                .createdAt(Instant.now())
                .isDraft(true)
                .contentSnapshot(snapshot)
                .study(study)
                .createdBy(user)
                .build();
        studyVersionRepository.save(draftVersion);
    }

    @Transactional(readOnly = true)
    public List<StudyResponse> getStudiesByUser(String username) {
        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new ResourceNotFoundException("User not found: " + username);
        }

        List<Study> ownerStudies = studyRepository.findByUserAndIsArchivedFalse(user);
        List<Study> memberStudies = studyRepository.findMemberStudiesByUserIdAndIsArchivedFalse(user.getId());

        return Stream.concat(ownerStudies.stream(), memberStudies.stream())
            .distinct()
            .sorted(Comparator.comparing(Study::getUpdatedAt,
                Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::toResponse)
                .collect(Collectors.toList());
    }
    @Transactional(readOnly = true)
    public List<StudyResponse> getAllStudies() {
        return studyRepository.findByIsArchivedFalse().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<StudyResponse> getStudiesForReview(String username) {
        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new ResourceNotFoundException("User not found: " + username);
        }
        verifyGlobalManager(user);

        return studyRepository.findInReviewStudiesForManager(user.getId()).stream()
                .map(this::toReviewListResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public StudyResponse getStudyForReview(Long id, String username) {
        Study study = studyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + id));

        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new ResourceNotFoundException("User not found: " + username);
        }
        verifyGlobalManager(user);

        boolean isMember = studyMemberRepository.existsByStudyIdAndUserId(study.getId(), user.getId());
        if (!isMember) {
            throw new AccessDeniedException("You do not have permission to review this study");
        }

        if (study.isArchived() || study.getStatus() != StudyStatus.IN_REVIEW) {
            throw new AccessDeniedException("You do not have permission to review this study");
        }

        StudyVersion frozenVersion = studyVersionRepository.findLatestFrozenByStudyId(study.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No submitted version found for study with id: " + id));

        return toReviewDetailResponse(study, frozenVersion);
    }

    @Transactional
    public void approveStudyForReview(Long id, String username) {
        Study study = studyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + id));
        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new ResourceNotFoundException("User not found: " + username);
        }
        verifyGlobalManager(user);
        verifyStudyReviewPermissions(study, user);

        // Mark the latest frozen version (the one that was submitted for review) as APPROVED.
        StudyVersion reviewed = studyVersionRepository.findLatestFrozenByStudyId(study.getId())
                .orElseThrow(() -> new IllegalStateException("No submitted version found for study " + id));
        reviewed.setReviewStatus(VersionReviewStatus.APPROVED);
        reviewed.setReviewReason(null);
        reviewed.setReviewedAt(Instant.now());
        reviewed.setReviewedBy(user);
        studyVersionRepository.save(reviewed);

        // Lock the study — approved studies become read-only.
        study.setStatus(StudyStatus.COMPLETED);
        study.setUpdatedAt(Instant.now());
        Study saved = studyRepository.save(study);

        eventPublisher.publishEvent(new StudyReviewDecisionEvent(
                saved.getId(),
                saved.getTitle(),
                username,
                StudyStatus.COMPLETED,
                null,
                Instant.now()));
    }

    @Transactional
    public void rejectStudyForReview(Long id, String reason, String username) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Reject reason is required");
        }

        Study study = studyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + id));
        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new ResourceNotFoundException("User not found: " + username);
        }
        verifyGlobalManager(user);
        verifyStudyReviewPermissions(study, user);

        // Stamp the reviewed version itself as REJECTED so it's filtered out of the revert list.
        StudyVersion reviewed = studyVersionRepository.findLatestFrozenByStudyId(study.getId())
                .orElseThrow(() -> new IllegalStateException("No submitted version found for study " + id));
        reviewed.setReviewStatus(VersionReviewStatus.REJECTED);
        reviewed.setReviewReason(reason.trim());
        reviewed.setReviewedAt(Instant.now());
        reviewed.setReviewedBy(user);
        studyVersionRepository.save(reviewed);

        // Send the study back to DRAFT so the engineer can address the feedback and resubmit.
        study.setStatus(StudyStatus.DRAFT);
        study.setUpdatedAt(Instant.now());
        Study saved = studyRepository.save(study);

        eventPublisher.publishEvent(new StudyReviewDecisionEvent(
                saved.getId(),
                saved.getTitle(),
                username,
                StudyStatus.REJECTED,
                reason.trim(),
                Instant.now()));
    }

    @Transactional(readOnly = true)
    public StudyResponse getStudyById(Long id, String username) {
        Study study = studyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + id));
        verifyOwnershipOrMembership(study, username);
        return toResponse(study);
    }

    @Transactional
    public StudyResponse updateStudy(Long id, UpdateStudyDTO dto, String username) {
        Study study = studyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + id));
        verifyOwnershipOrMembership(study, username);
        verifyStudyEditable(study);

        if (dto.getTitle() != null) study.setTitle(dto.getTitle());
        if (dto.getObjectives() != null) study.setObjectives(dto.getObjectives());
        if (dto.getTechnologies() != null) study.setTechnologies(dto.getTechnologies());
        if (dto.getConstraints() != null) study.setConstraints(dto.getConstraints());
        if (dto.getStakeholders() != null) study.setStakeholders(dto.getStakeholders());
        study.setUpdatedAt(Instant.now());

        Study saved = studyRepository.save(study);
        return toResponse(saved);
    }

    @Transactional
    public StudyResponse updateStudyStatus(Long id, StudyStatus status, String username) {
        Study study = studyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + id));
        verifyOwnershipOrMembership(study, username);
        verifyStudyEditable(study);

        study.setStatus(status);
        study.setUpdatedAt(Instant.now());

        Study saved = studyRepository.save(study);
        return toResponse(saved);
    }

    @Transactional
    public StudyVersionResponse submitStudy(Long id, SubmitStudyDTO dto, String username) {
        Study study = studyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + id));
        verifyOwnershipOrMembership(study, username);
        verifyStudyEditable(study);

        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new ResourceNotFoundException("User not found: " + username);
        }

        if (dto == null || dto.getVersionType() == null) {
            throw new IllegalArgumentException("Version type is required for submissions");
        }
        if (dto.getChangesSummary() == null || dto.getChangesSummary().isBlank()) {
            throw new IllegalArgumentException("Changes summary is required for submissions");
        }

        // Find the current draft
        StudyVersion draft = studyVersionRepository.findDraftByStudyId(study.getId())
                .orElseThrow(() -> new IllegalStateException("No draft version found for study"));

        // Update draft snapshot with current study content before freezing
        StudySnapshot currentSnapshot = createStudySnapshot(study);
        draft.setContentSnapshot(currentSnapshot);

        // Calculate the frozen version number based on version type
        int frozenMajor;
        int frozenMinor;
        if (dto.getVersionType() == SubmitStudyDTO.VersionType.MAJOR) {
            frozenMajor = draft.getMajorVersion() + 1;
            frozenMinor = 0;
        } else {
            frozenMajor = draft.getMajorVersion();
            frozenMinor = draft.getMinorVersion();
        }

        // Freeze the draft (promote it to a frozen version)
        draft.setMajorVersion(frozenMajor);
        draft.setMinorVersion(frozenMinor);
        draft.setChangesSummary(dto.getChangesSummary());
        draft.setDraft(false);
        draft.setReviewStatus(VersionReviewStatus.PENDING);
        draft.setReviewReason(null);
        draft.setReviewedAt(null);
        draft.setReviewedBy(null);
        draft.setCreatedAt(Instant.now());
        StudyVersion frozenVersion = studyVersionRepository.save(draft);

        // Create a new draft immediately (one minor version ahead)
        StudyVersion newDraft = StudyVersion.builder()
                .majorVersion(frozenMajor)
                .minorVersion(frozenMinor + 1)
                .changesSummary(null)
                .createdAt(Instant.now())
                .isDraft(true)
                .contentSnapshot(currentSnapshot)
                .study(study)
                .createdBy(user)
                .build();
        studyVersionRepository.save(newDraft);

        study.setStatus(StudyStatus.IN_REVIEW);
        study.setUpdatedAt(Instant.now());
        Study saved = studyRepository.save(study);

        eventPublisher.publishEvent(new StudySubmittedEvent(
            saved.getId(),
            saved.getTitle(),
            username,
            Instant.now()
        ));

        return toVersionResponse(frozenVersion);
    }

    /**
     * Updates the draft version snapshot with current study content.
     * Called when sections are modified.
     */
    @Transactional
    public void updateDraftSnapshot(Long studyId) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + studyId));

        StudyVersion draft = studyVersionRepository.findDraftByStudyId(studyId)
                .orElse(null);

        if (draft != null) {
            StudySnapshot snapshot = createStudySnapshot(study);
            draft.setContentSnapshot(snapshot);
            draft.setCreatedAt(Instant.now());
            studyVersionRepository.save(draft);
        }
    }

    /**
     * Reverts a study to a previous version.
     * This is a "view/load" action - only updates Study.sections, does NOT touch the draft.
     * The draft remains untouched until the engineer calls saveAfterRevert.
     */
    @Transactional
    public StudyResponse revertToVersion(Long studyId, Long versionId, String username) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + studyId));
        verifyOwnershipOrMembership(study, username);
        verifyStudyEditable(study);

        // Get the version to revert to
        StudyVersion targetVersion = studyVersionRepository.findById(versionId)
                .orElseThrow(() -> new ResourceNotFoundException("Version not found with id: " + versionId));

        if (!targetVersion.getStudy().getId().equals(studyId)) {
            throw new AccessDeniedException("Version does not belong to this study");
        }

        // Rejected versions are read-only — they can be consulted but not used as a revert target.
        if (targetVersion.getReviewStatus() == VersionReviewStatus.REJECTED) {
            throw new AccessDeniedException(
                    "This version was rejected by a manager and cannot be used as a revert target.");
        }

        // Load the old version's snapshot into Study.sections
        // Draft is NOT touched - this is purely a "load into view" action
        StudySnapshot snapshot = targetVersion.getContentSnapshot();
        if (snapshot != null) {
            study.setTitle(snapshot.title());
            study.setObjectives(snapshot.objectives());
            study.setTechnologies(snapshot.technologies());
            study.setConstraints(snapshot.constraints());
            study.setStakeholders(snapshot.stakeholders());

            // Clear existing sections and recreate from snapshot
            study.getSections().clear();
            if (snapshot.sections() != null) {
                for (StudySnapshot.SectionSnapshot sectionSnapshot : snapshot.sections()) {
                    Section section = Section.builder()
                            .title(sectionSnapshot.title())
                            .content(sectionSnapshot.content())
                            .orderNumber(sectionSnapshot.orderNumber())
                            .isGeneratedByAI(sectionSnapshot.isGeneratedByAI())
                            .createdAt(Instant.now())
                            .updatedAt(Instant.now())
                            .study(study)
                            .build();
                    study.getSections().add(section);
                }
            }
        }

        study.setUpdatedAt(Instant.now());
        Study saved = studyRepository.save(study);

        return toResponse(saved);
    }

    /**
     * Saves changes after a revert operation.
     * Freezes the current draft as-is (with its original content before revert),
     * then creates a new draft with the current Study.sections content.
     */
    @Transactional
    public StudyVersionResponse saveAfterRevert(Long studyId, String changesSummary, String username) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + studyId));
        verifyOwnershipOrMembership(study, username);
        verifyStudyEditable(study);

        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new ResourceNotFoundException("User not found: " + username);
        }

        if (changesSummary == null || changesSummary.isBlank()) {
            throw new IllegalArgumentException("Changes summary is required");
        }

        // Find the current draft
        StudyVersion draft = studyVersionRepository.findDraftByStudyId(studyId)
                .orElseThrow(() -> new IllegalStateException("No draft version found for study"));

        // Freeze the draft AS-IS (with its original content before the revert)
        // The draft still has the old content since revert didn't touch it
        draft.setChangesSummary(changesSummary);
        draft.setDraft(false);
        draft.setCreatedAt(Instant.now());
        StudyVersion frozenVersion = studyVersionRepository.save(draft);

        // Create a new draft with the CURRENT Study.sections content (post-revert edits)
        StudySnapshot currentSnapshot = createStudySnapshot(study);
        StudyVersion newDraft = StudyVersion.builder()
                .majorVersion(frozenVersion.getMajorVersion())
                .minorVersion(frozenVersion.getMinorVersion() + 1)
                .changesSummary(null)
                .createdAt(Instant.now())
                .isDraft(true)
                .contentSnapshot(currentSnapshot)
                .study(study)
                .createdBy(user)
                .build();
        studyVersionRepository.save(newDraft);

        return toVersionResponse(frozenVersion);
    }

    @Transactional(readOnly = true)
    public StudyVersionResponse getDraft(Long studyId, String username) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + studyId));
        verifyOwnershipOrMembership(study, username);

        StudyVersion draft = studyVersionRepository.findDraftByStudyId(studyId)
                .orElseThrow(() -> new ResourceNotFoundException("No draft found for study"));

        return toVersionResponse(draft);
    }

    private StudySnapshot createStudySnapshot(Study study) {
        List<StudySnapshot.SectionSnapshot> sectionSnapshots = study.getSections() != null
                ? study.getSections().stream()
                        .map(s -> new StudySnapshot.SectionSnapshot(
                                s.getId(),
                                s.getTitle(),
                                s.getContent(),
                                s.getOrderNumber(),
                                s.isGeneratedByAI()))
                        .collect(Collectors.toList())
                : Collections.emptyList();

        return new StudySnapshot(
                study.getTitle(),
                study.getObjectives(),
                study.getTechnologies(),
                study.getConstraints(),
                study.getStakeholders(),
                sectionSnapshots
        );
    }

    @Transactional(readOnly = true)
    public List<StudyVersionResponse> getStudyVersions(Long studyId, String username) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + studyId));
        verifyOwnershipOrMembership(study, username);

        // Return only frozen versions (not drafts)
        return studyVersionRepository.findByStudyIdAndIsDraftFalseOrderByMajorVersionDescMinorVersionDesc(studyId)
                .stream()
                .map(this::toVersionResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public StudyVersionResponse getStudyVersion(Long studyId, Long versionId, String username) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + studyId));
        verifyOwnershipOrMembership(study, username);

        StudyVersion version = studyVersionRepository.findById(versionId)
                .orElseThrow(() -> new ResourceNotFoundException("Version not found with id: " + versionId));

        if (!version.getStudy().getId().equals(studyId)) {
            throw new AccessDeniedException("Version does not belong to this study");
        }

        return toVersionResponse(version);
    }

    private StudyVersionResponse toVersionResponse(StudyVersion version) {
        return StudyVersionResponse.builder()
                .id(version.getId())
                .majorVersion(version.getMajorVersion())
                .minorVersion(version.getMinorVersion())
                .versionLabel(version.getMajorVersion() + "." + version.getMinorVersion())
                .changesSummary(version.getChangesSummary())
                .createdAt(version.getCreatedAt() != null ? version.getCreatedAt().toString() : null)
                .createdBy(version.getCreatedBy() != null ? version.getCreatedBy().getUsername() : null)
                .isDraft(version.isDraft())
                .reviewStatus(version.getReviewStatus())
                .reviewReason(version.getReviewReason())
                .reviewedAt(version.getReviewedAt() != null ? version.getReviewedAt().toString() : null)
                .reviewedBy(version.getReviewedBy() != null ? version.getReviewedBy().getUsername() : null)
                .build();
    }

    @Transactional
    public void archiveStudy(Long id, String username) {
        Study study = studyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + id));
        verifyOwnershipOrMembership(study, username);

        study.setArchived(true);
        study.setUpdatedAt(Instant.now());
        studyRepository.save(study);
    }

    @Transactional
    public void deleteStudy(Long id, String username) {
        Study study = studyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + id));
        verifyOwnership(study, username);
        studyRepository.delete(study);
    }

    @Transactional
    public StudyResponse addTemplateToStudy(Long studyId, Long templateId, String username) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + studyId));
        verifyOwnershipOrMembership(study, username);
        verifyStudyEditable(study);

        Template template = templateRepository.findById(templateId)
                .orElseThrow(() -> new ResourceNotFoundException("Template not found with id: " + templateId));

        // Check if already attached
        boolean alreadyAttached = study.getStudyTemplates().stream()
                .anyMatch(st -> st.getTemplate().getId().equals(templateId));
        if (alreadyAttached) {
            return toResponse(study);
        }

        int maxOrder = study.getStudyTemplates().stream()
                .mapToInt(st -> st.getOrderNumber() != null ? st.getOrderNumber() : 0)
                .max().orElse(0);

        StudyTemplate st = StudyTemplate.builder()
                .study(study)
                .template(template)
                .orderNumber(maxOrder + 1)
                .addedAt(Instant.now())
                .build();
        study.getStudyTemplates().add(st);
        study.setUpdatedAt(Instant.now());

        Study saved = studyRepository.save(study);
        return toResponse(saved);
    }

    @Transactional
    public StudyResponse removeTemplateFromStudy(Long studyId, Long templateId, String username) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new ResourceNotFoundException("Study not found with id: " + studyId));
        verifyOwnershipOrMembership(study, username);
        verifyStudyEditable(study);

        study.getStudyTemplates().removeIf(st -> st.getTemplate().getId().equals(templateId));
        study.setUpdatedAt(Instant.now());

        Study saved = studyRepository.save(study);
        return toResponse(saved);
    }

    private void verifyOwnership(Study study, String username) {
        if (!study.getUser().getUsername().equals(username)) {
            throw new AccessDeniedException("You do not have permission to access this study");
        }
    }

    private void verifyOwnershipOrMembership(Study study, String username) {
        if (study.getUser().getUsername().equals(username)) {
            return;
        }

        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new ResourceNotFoundException("User not found: " + username);
        }

        boolean isMember = studyMemberRepository.existsByStudyIdAndUserId(study.getId(), user.getId());
        if (!isMember) {
            throw new AccessDeniedException("You do not have permission to access this study");
        }
    }

    private void verifyGlobalManager(User user) {
        if (user.getRoles() == null || !user.getRoles().contains(UserRole.MANAGER)) {
            throw new AccessDeniedException("Manager role is required");
        }
    }

    private void verifyStudyReviewPermissions(Study study, User user) {
        boolean isMember = studyMemberRepository.existsByStudyIdAndUserId(study.getId(), user.getId());
        if (!isMember) {
            throw new AccessDeniedException("You do not have permission to review this study");
        }

        if (study.isArchived() || study.getStatus() != StudyStatus.IN_REVIEW) {
            throw new AccessDeniedException("You do not have permission to review this study");
        }
    }

    /**
     * A study is locked (read-only) once its latest submitted version has been APPROVED by a manager.
     * Older rows persisted before this flow carry the APPROVED status directly — both are treated
     * as locked. Any mutating endpoint must call this guard first.
     */
    void verifyStudyEditable(Study study) {
        StudyStatus s = study.getStatus();
        if (s == StudyStatus.COMPLETED || s == StudyStatus.APPROVED) {
            throw new AccessDeniedException(
                    "This study has been approved and is now read-only — no further edits are allowed.");
        }
    }

    private StudyResponse toResponse(Study study) {
        List<SectionResponse> sectionResponses = study.getSections() != null
                ? study.getSections().stream()
                        .map(this::toSectionResponse)
                        .collect(Collectors.toList())
                : Collections.emptyList();

        // Get current version if exists (latest frozen version)
        StudyVersionResponse currentVersion = studyVersionRepository.findLatestFrozenByStudyId(study.getId())
                .map(this::toVersionResponse)
                .orElse(null);

        return StudyResponse.builder()
                .id(study.getId())
                .title(study.getTitle())
                .objectives(study.getObjectives())
                .technologies(study.getTechnologies())
                .constraints(study.getConstraints())
                .status(study.getStatus())
                .createdByUserId(study.getUser().getUsername())
                .createdAt(study.getCreatedAt() != null ? study.getCreatedAt().toString() : null)
                .updatedAt(study.getUpdatedAt() != null ? study.getUpdatedAt().toString() : null)
                .sections(sectionResponses)
                .templates(toTemplateResponses(study))
                .members(toMemberResponses(study))
                .currentVersion(currentVersion)
                .build();
    }

    private List<StudyMemberResponse> toMemberResponses(Study study) {
        if (study.getMembers() == null) {
            return Collections.emptyList();
        }
        return study.getMembers().stream()
                .map(m -> new StudyMemberResponse(
                        m.getId(),
                        m.getUser() != null ? m.getUser().getId() : null,
                        m.getUser() != null ? m.getUser().getUsername() : null,
                        m.getRole(),
                        m.getAddedAt()))
                .collect(Collectors.toList());
    }

            private StudyResponse toReviewListResponse(Study study) {
                StudyVersion frozenVersion = studyVersionRepository.findLatestFrozenByStudyId(study.getId()).orElse(null);
                StudyVersionResponse currentVersion = frozenVersion != null ? toVersionResponse(frozenVersion) : null;
                StudySnapshot snapshot = frozenVersion != null ? frozenVersion.getContentSnapshot() : null;

            return StudyResponse.builder()
                .id(study.getId())
                    .title(snapshot != null ? snapshot.title() : study.getTitle())
                    .objectives(snapshot != null ? snapshot.objectives() : study.getObjectives())
                    .technologies(snapshot != null ? snapshot.technologies() : study.getTechnologies())
                    .constraints(snapshot != null ? snapshot.constraints() : study.getConstraints())
                .status(study.getStatus())
                .createdByUserId(study.getUser().getUsername())
                .createdAt(study.getCreatedAt() != null ? study.getCreatedAt().toString() : null)
                .updatedAt(study.getUpdatedAt() != null ? study.getUpdatedAt().toString() : null)
                .sections(Collections.emptyList())
                .templates(toTemplateResponses(study))
                .currentVersion(currentVersion)
                .build();
            }

            private StudyResponse toReviewDetailResponse(Study study, StudyVersion frozenVersion) {
            StudySnapshot snapshot = frozenVersion.getContentSnapshot();

            List<SectionResponse> sectionResponses = snapshot != null && snapshot.sections() != null
                ? snapshot.sections().stream()
                    .map(s -> SectionResponse.builder()
                        .id(s.id())
                        .title(s.title())
                        .content(s.content())
                        .orderNumber(s.orderNumber())
                        .studyId(study.getId())
                        .isGeneratedByAI(s.isGeneratedByAI())
                        .createdAt(null)
                        .updatedAt(null)
                        .build())
                    .collect(Collectors.toList())
                : Collections.emptyList();

            return StudyResponse.builder()
                .id(study.getId())
                .title(snapshot != null ? snapshot.title() : study.getTitle())
                .objectives(snapshot != null ? snapshot.objectives() : study.getObjectives())
                .technologies(snapshot != null ? snapshot.technologies() : study.getTechnologies())
                .constraints(snapshot != null ? snapshot.constraints() : study.getConstraints())
                .status(study.getStatus())
                .createdByUserId(study.getUser().getUsername())
                .createdAt(study.getCreatedAt() != null ? study.getCreatedAt().toString() : null)
                .updatedAt(study.getUpdatedAt() != null ? study.getUpdatedAt().toString() : null)
                .sections(sectionResponses)
                .templates(toTemplateResponses(study))
                .currentVersion(toVersionResponse(frozenVersion))
                .build();
            }

    private List<TemplateResponse> toTemplateResponses(Study study) {
        if (study.getStudyTemplates() == null || study.getStudyTemplates().isEmpty()) {
            return Collections.emptyList();
        }
        return study.getStudyTemplates().stream()
                .map(st -> {
                    Template t = st.getTemplate();
                    return TemplateResponse.builder()
                            .id(t.getId())
                            .name(t.getName())
                            .description(t.getDescription())
                            .structure(t.getStructure())
                            .shared(t.getShared())
                            .createdAt(t.getCreatedAt())
                            .updatedAt(t.getUpdatedAt())
                            .archived(t.isArchived())
                            .official(t.isOfficial())
                            .createdBy(t.getUser() != null ? t.getUser().getUsername() : null)
                            .build();
                })
                .collect(Collectors.toList());
    }

    private SectionResponse toSectionResponse(Section section) {
        return SectionResponse.builder()
                .id(section.getId())
                .title(section.getTitle())
                .content(section.getContent())
                .orderNumber(section.getOrderNumber())
                .templateName(section.getTemplateName())
                .studyId(section.getStudy().getId())
                .isGeneratedByAI(section.isGeneratedByAI())
                .createdAt(section.getCreatedAt() != null ? section.getCreatedAt().toString() : null)
                .updatedAt(section.getUpdatedAt() != null ? section.getUpdatedAt().toString() : null)
                .build();
    }
}
