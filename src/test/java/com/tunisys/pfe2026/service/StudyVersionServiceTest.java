package com.tunisys.pfe2026.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.tunisys.pfe2026.dto.StudySnapshot;
import com.tunisys.pfe2026.dto.StudyVersionResponse;
import com.tunisys.pfe2026.entity.Section;
import com.tunisys.pfe2026.entity.Study;
import com.tunisys.pfe2026.entity.StudyStatus;
import com.tunisys.pfe2026.entity.StudyVersion;
import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.entity.VersionReviewStatus;
import com.tunisys.pfe2026.exception.AccessDeniedException;
import com.tunisys.pfe2026.exception.ResourceNotFoundException;
import com.tunisys.pfe2026.repository.StudyMemberRepository;
import com.tunisys.pfe2026.repository.StudyRepository;
import com.tunisys.pfe2026.repository.StudyVersionRepository;
import com.tunisys.pfe2026.repository.TemplateRepository;
import com.tunisys.pfe2026.repository.UserRepository;

/**
 * Tests for the version-subsystem methods on StudyService:
 *   updateDraftSnapshot, revertToVersion, saveAfterRevert,
 *   getDraft, getStudyVersions, getStudyVersion.
 *
 * Sibling to StudyServiceTest, which covers create / update / submit / archive
 * and the manager-side approve/reject flows. Splitting these out keeps each
 * test class focused and readable.
 */
@ExtendWith(MockitoExtension.class)
class StudyVersionServiceTest {

    @Mock private StudyRepository studyRepository;
    @Mock private StudyMemberRepository studyMemberRepository;
    @Mock private StudyVersionRepository studyVersionRepository;
    @Mock private UserRepository userRepository;
    @Mock private TemplateRepository templateRepository;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private StudyService studyService;

    private User owner;
    private Study study;

    @BeforeEach
    void setUp() {
        owner = User.builder().id(1L).username("engineer1").build();

        study = Study.builder()
                .id(10L)
                .title("Live Title")
                .objectives("Live Objectives")
                .technologies("Java, Spring")
                .constraints("Budget")
                .stakeholders("Team A")
                .status(StudyStatus.DRAFT)
                .user(owner)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .isArchived(false)
                .sections(new ArrayList<>())
                .studyTemplates(new ArrayList<>())
                .build();
    }

    // ──────────────────────────── helpers ────────────────────────────

    private StudyVersion draftVersion(int major, int minor) {
        return StudyVersion.builder()
                .id(100L + major * 10 + minor)
                .majorVersion(major)
                .minorVersion(minor)
                .isDraft(true)
                .study(study)
                .createdBy(owner)
                .createdAt(Instant.now())
                .contentSnapshot(snapshotOf("seed", List.of()))
                .build();
    }

    private StudyVersion frozenVersion(int major, int minor) {
        return StudyVersion.builder()
                .id(200L + major * 10 + minor)
                .majorVersion(major)
                .minorVersion(minor)
                .isDraft(false)
                .changesSummary("Submitted " + major + "." + minor)
                .study(study)
                .createdBy(owner)
                .createdAt(Instant.now())
                .contentSnapshot(snapshotOf("Frozen " + major + "." + minor,
                        List.of(new StudySnapshot.SectionSnapshot(
                                1L, "Snapshot Section", "Snapshot Content", 1, false))))
                .reviewStatus(VersionReviewStatus.PENDING)
                .build();
    }

    private StudySnapshot snapshotOf(String title, List<StudySnapshot.SectionSnapshot> sections) {
        return new StudySnapshot(title, "obj", "tech", "constraints", "stakeholders", sections);
    }

    // ──────────────────────── updateDraftSnapshot ────────────────────────

    @Test
    void updateDraftSnapshot_shouldRefreshSnapshotFromCurrentStudy() {
        // Live study has one section that isn't in the draft's old snapshot yet.
        study.getSections().add(Section.builder()
                .id(50L).title("New section").content("body")
                .orderNumber(1).isGeneratedByAI(false).study(study).build());
        StudyVersion draft = draftVersion(1, 1);

        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(studyVersionRepository.findDraftByStudyId(10L)).thenReturn(Optional.of(draft));

        studyService.updateDraftSnapshot(10L);

        // Captures the saved draft so we can assert its snapshot was rebuilt.
        ArgumentCaptor<StudyVersion> captor = ArgumentCaptor.forClass(StudyVersion.class);
        verify(studyVersionRepository).save(captor.capture());
        StudySnapshot newSnap = captor.getValue().getContentSnapshot();
        assertNotNull(newSnap);
        assertEquals("Live Title", newSnap.title());
        assertEquals(1, newSnap.sections().size());
        assertEquals("New section", newSnap.sections().get(0).title());
    }

    @Test
    void updateDraftSnapshot_whenNoDraftExists_shouldNoOp() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(studyVersionRepository.findDraftByStudyId(10L)).thenReturn(Optional.empty());

        // No throw, no save — this is called eagerly from other paths and must stay quiet.
        studyService.updateDraftSnapshot(10L);

        verify(studyVersionRepository, never()).save(any(StudyVersion.class));
    }

    @Test
    void updateDraftSnapshot_studyNotFound_shouldThrow() {
        when(studyRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> studyService.updateDraftSnapshot(99L));
        verify(studyVersionRepository, never()).save(any(StudyVersion.class));
    }

    // ──────────────────────────── revertToVersion ────────────────────────────

    @Test
    void revertToVersion_shouldReplaceLiveSectionsWithSnapshot() {
        // Live study currently has two sections.
        study.getSections().add(Section.builder()
                .id(60L).title("Live A").content("a").orderNumber(1).study(study).build());
        study.getSections().add(Section.builder()
                .id(61L).title("Live B").content("b").orderNumber(2).study(study).build());

        StudyVersion target = frozenVersion(1, 0);

        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(studyVersionRepository.findById(target.getId())).thenReturn(Optional.of(target));
        when(studyRepository.save(any(Study.class))).thenAnswer(inv -> inv.getArgument(0));

        studyService.revertToVersion(10L, target.getId(), "engineer1");

        // Live sections should now mirror the snapshot's single section.
        assertEquals(1, study.getSections().size());
        assertEquals("Snapshot Section", study.getSections().get(0).getTitle());
        assertEquals("Snapshot Content", study.getSections().get(0).getContent());
        // Top-level study metadata was restored too.
        assertEquals("Frozen 1.0", study.getTitle());
        // Revert is a "load into view" — must NOT touch the draft.
        verify(studyVersionRepository, never()).save(any(StudyVersion.class));
    }

    @Test
    void revertToVersion_targetVersionNotFound_shouldThrow() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(studyVersionRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> studyService.revertToVersion(10L, 999L, "engineer1"));
    }

    @Test
    void revertToVersion_versionFromDifferentStudy_shouldThrow() {
        // Build a frozen version that belongs to ANOTHER study (id 77).
        Study otherStudy = Study.builder().id(77L).user(owner).build();
        StudyVersion foreignVersion = StudyVersion.builder()
                .id(300L).majorVersion(1).minorVersion(0).isDraft(false)
                .study(otherStudy)
                .contentSnapshot(snapshotOf("foreign", List.of()))
                .build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(studyVersionRepository.findById(300L)).thenReturn(Optional.of(foreignVersion));

        assertThrows(AccessDeniedException.class,
                () -> studyService.revertToVersion(10L, 300L, "engineer1"));
    }

    @Test
    void revertToVersion_rejectedVersion_shouldThrow() {
        // Rejected versions are read-only — engineers can consult but never revert to them.
        StudyVersion rejected = frozenVersion(1, 0);
        rejected.setReviewStatus(VersionReviewStatus.REJECTED);
        rejected.setReviewReason("Manager said no");

        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(studyVersionRepository.findById(rejected.getId())).thenReturn(Optional.of(rejected));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class,
                () -> studyService.revertToVersion(10L, rejected.getId(), "engineer1"));
        assertTrue(ex.getMessage().toLowerCase().contains("rejected"));
    }

    @Test
    void revertToVersion_onCompletedStudy_shouldThrow() {
        // A locked (COMPLETED) study must refuse any edit path — including revert.
        study.setStatus(StudyStatus.COMPLETED);

        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));

        assertThrows(AccessDeniedException.class,
                () -> studyService.revertToVersion(10L, 200L, "engineer1"));
        // We failed before touching the version repo.
        verify(studyVersionRepository, never()).findById(any());
    }

    // ─────────────────────────── saveAfterRevert ────────────────────────────

    @Test
    void saveAfterRevert_shouldFreezeDraftAndCreateNewDraft() {
        StudyVersion draft = draftVersion(1, 2);

        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(userRepository.findByUsername("engineer1")).thenReturn(owner);
        when(studyVersionRepository.findDraftByStudyId(10L)).thenReturn(Optional.of(draft));
        when(studyVersionRepository.save(any(StudyVersion.class))).thenAnswer(inv -> inv.getArgument(0));

        StudyVersionResponse result = studyService.saveAfterRevert(10L, "post-revert edits", "engineer1");

        // Exactly two saves: one to freeze the existing draft, one for the brand-new draft.
        ArgumentCaptor<StudyVersion> savedVersions = ArgumentCaptor.forClass(StudyVersion.class);
        verify(studyVersionRepository, times(2)).save(savedVersions.capture());

        List<StudyVersion> all = savedVersions.getAllValues();
        StudyVersion frozen = all.get(0);
        StudyVersion newDraft = all.get(1);

        // Frozen: the previous draft, now sealed with the changes summary.
        assertFalse(frozen.isDraft());
        assertEquals("post-revert edits", frozen.getChangesSummary());

        // New draft: one minor version ahead, isDraft=true, has the engineer as createdBy.
        assertTrue(newDraft.isDraft());
        assertEquals(draft.getMajorVersion(), newDraft.getMajorVersion());
        assertEquals(draft.getMinorVersion() + 1, newDraft.getMinorVersion());
        assertEquals(owner, newDraft.getCreatedBy());
        assertNull(newDraft.getChangesSummary());

        // The returned response references the frozen version.
        assertNotNull(result);
        assertEquals(frozen.getMajorVersion() + "." + frozen.getMinorVersion(), result.getVersionLabel());
    }

    @Test
    void saveAfterRevert_blankSummary_shouldThrow() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(userRepository.findByUsername("engineer1")).thenReturn(owner);

        assertThrows(IllegalArgumentException.class,
                () -> studyService.saveAfterRevert(10L, "   ", "engineer1"));
        verify(studyVersionRepository, never()).save(any(StudyVersion.class));
    }

    @Test
    void saveAfterRevert_noDraftExists_shouldThrowIllegalState() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(userRepository.findByUsername("engineer1")).thenReturn(owner);
        when(studyVersionRepository.findDraftByStudyId(10L)).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class,
                () -> studyService.saveAfterRevert(10L, "summary", "engineer1"));
    }

    @Test
    void saveAfterRevert_userNotFound_shouldThrow() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(userRepository.findByUsername("ghost")).thenReturn(null);

        assertThrows(ResourceNotFoundException.class,
                () -> studyService.saveAfterRevert(10L, "summary", "ghost"));
    }

    @Test
    void saveAfterRevert_onCompletedStudy_shouldThrow() {
        study.setStatus(StudyStatus.COMPLETED);

        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));

        assertThrows(AccessDeniedException.class,
                () -> studyService.saveAfterRevert(10L, "summary", "engineer1"));
        verify(studyVersionRepository, never()).save(any(StudyVersion.class));
    }

    // ─────────────────────────────── getDraft ───────────────────────────────

    @Test
    void getDraft_shouldReturnExistingDraft() {
        StudyVersion draft = draftVersion(2, 3);

        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(studyVersionRepository.findDraftByStudyId(10L)).thenReturn(Optional.of(draft));

        StudyVersionResponse response = studyService.getDraft(10L, "engineer1");

        assertNotNull(response);
        assertEquals("2.3", response.getVersionLabel());
        assertTrue(response.isDraft());
    }

    @Test
    void getDraft_whenNoDraftExists_shouldThrow() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(studyVersionRepository.findDraftByStudyId(10L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> studyService.getDraft(10L, "engineer1"));
    }

    @Test
    void getDraft_nonOwnerNonMember_shouldThrowAccessDenied() {
        User outsider = User.builder().id(2L).username("outsider").build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(userRepository.findByUsername("outsider")).thenReturn(outsider);
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 2L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> studyService.getDraft(10L, "outsider"));
    }

    // ──────────────────────────── getStudyVersions ────────────────────────────

    @Test
    void getStudyVersions_shouldReturnOnlyFrozenSortedDesc() {
        StudyVersion v10 = frozenVersion(1, 0);
        StudyVersion v11 = frozenVersion(1, 1);
        StudyVersion v20 = frozenVersion(2, 0);

        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        // Repository already returns them in major DESC, minor DESC order.
        when(studyVersionRepository.findByStudyIdAndIsDraftFalseOrderByMajorVersionDescMinorVersionDesc(10L))
                .thenReturn(List.of(v20, v11, v10));

        List<StudyVersionResponse> versions = studyService.getStudyVersions(10L, "engineer1");

        assertEquals(3, versions.size());
        assertEquals("2.0", versions.get(0).getVersionLabel());
        assertEquals("1.1", versions.get(1).getVersionLabel());
        assertEquals("1.0", versions.get(2).getVersionLabel());
        versions.forEach(v -> assertFalse(v.isDraft()));
    }

    @Test
    void getStudyVersions_whenNoneExist_shouldReturnEmptyList() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(studyVersionRepository.findByStudyIdAndIsDraftFalseOrderByMajorVersionDescMinorVersionDesc(10L))
                .thenReturn(List.of());

        List<StudyVersionResponse> versions = studyService.getStudyVersions(10L, "engineer1");

        assertTrue(versions.isEmpty());
    }

    // ───────────────────────────── getStudyVersion ─────────────────────────────

    @Test
    void getStudyVersion_shouldReturnVersionWhenItBelongsToStudy() {
        StudyVersion frozen = frozenVersion(3, 2);

        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(studyVersionRepository.findById(frozen.getId())).thenReturn(Optional.of(frozen));

        StudyVersionResponse response = studyService.getStudyVersion(10L, frozen.getId(), "engineer1");

        assertNotNull(response);
        assertEquals("3.2", response.getVersionLabel());
    }

    @Test
    void getStudyVersion_versionNotFound_shouldThrow() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(studyVersionRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> studyService.getStudyVersion(10L, 404L, "engineer1"));
    }

    @Test
    void getStudyVersion_versionFromDifferentStudy_shouldThrow() {
        // Same setup as the revert-foreign-version case — a version whose study.id != studyId.
        Study otherStudy = Study.builder().id(77L).user(owner).build();
        StudyVersion foreign = StudyVersion.builder()
                .id(300L).majorVersion(1).minorVersion(0).isDraft(false)
                .study(otherStudy)
                .contentSnapshot(snapshotOf("foreign", List.of()))
                .build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(studyVersionRepository.findById(300L)).thenReturn(Optional.of(foreign));

        assertThrows(AccessDeniedException.class,
                () -> studyService.getStudyVersion(10L, 300L, "engineer1"));
    }
}
