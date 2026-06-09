package com.tunisys.pfe2026.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.context.ApplicationEventPublisher;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tunisys.pfe2026.dto.CreateSectionDTO;
import com.tunisys.pfe2026.dto.CreateStudyDTO;
import com.tunisys.pfe2026.dto.StudySnapshot;
import com.tunisys.pfe2026.dto.StudyResponse;
import com.tunisys.pfe2026.dto.SubmitStudyDTO;
import com.tunisys.pfe2026.dto.UpdateStudyDTO;
import com.tunisys.pfe2026.entity.Section;
import com.tunisys.pfe2026.entity.Study;
import com.tunisys.pfe2026.entity.StudyMember;
import com.tunisys.pfe2026.entity.StudyMemberRole;
import com.tunisys.pfe2026.entity.StudyStatus;
import com.tunisys.pfe2026.entity.StudyVersion;
import com.tunisys.pfe2026.entity.VersionReviewStatus;
import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.entity.UserRole;
import com.tunisys.pfe2026.event.StudySubmittedEvent;
import com.tunisys.pfe2026.event.StudyReviewDecisionEvent;
import com.tunisys.pfe2026.exception.AccessDeniedException;
import com.tunisys.pfe2026.exception.ResourceNotFoundException;
import com.tunisys.pfe2026.repository.StudyMemberRepository;
import com.tunisys.pfe2026.repository.StudyRepository;
import com.tunisys.pfe2026.repository.StudyVersionRepository;
import com.tunisys.pfe2026.repository.TemplateRepository;
import com.tunisys.pfe2026.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
public class StudyServiceTest {

    @Mock
    private StudyRepository studyRepository;

    @Mock
    private StudyMemberRepository studyMemberRepository;

    @Mock
    private StudyVersionRepository studyVersionRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TemplateRepository templateRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private StudyService studyService;

    private User testUser;
    private Study testStudy;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L)
                .username("engineer1")
                .build();

        testStudy = Study.builder()
                .id(10L)
                .title("Test Study")
                .objectives("Objectives")
                .technologies("Java, Spring")
                .constraints("Budget")
                .stakeholders("Team A")
                .status(StudyStatus.DRAFT)
                .user(testUser)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .isArchived(false)
                .sections(new ArrayList<>())
                .studyTemplates(new ArrayList<>())
                .build();
    }

    // ─── createStudy ────────────────────────────────────────────

    @Test
    void createStudy_shouldCreateAndReturnStudy() {
        CreateStudyDTO dto = CreateStudyDTO.builder()
                .title("New Study")
                .objectives("Obj")
                .technologies("Python")
                .constraints("Time")
                .stakeholders("Team B")
                .sections(List.of(
                        CreateSectionDTO.builder()
                                .title("Intro")
                                .content("Introduction content")
                                .orderNumber(1)
                                .isGeneratedByAI(false)
                                .build()
                ))
                .build();

        when(userRepository.findByUsername("engineer1")).thenReturn(testUser);
        when(studyRepository.save(any(Study.class))).thenAnswer(inv -> {
            Study s = inv.getArgument(0);
            s.setId(20L);
            return s;
        });
        when(studyVersionRepository.save(any(StudyVersion.class))).thenAnswer(inv -> inv.getArgument(0));

        StudyResponse response = studyService.createStudy(dto, "engineer1");

        assertNotNull(response);
        assertEquals("New Study", response.getTitle());
        assertEquals(StudyStatus.DRAFT, response.getStatus());
        assertEquals("engineer1", response.getCreatedByUserId());
        assertEquals(1, response.getSections().size());
        assertEquals("Intro", response.getSections().get(0).getTitle());
        verify(studyRepository).save(any(Study.class));
        // Verify that v1.0 frozen + v1.1 draft are created
        verify(studyVersionRepository, times(2)).save(any(StudyVersion.class));
    }

    @Test
    void createStudy_shouldAddOwnerAsStudyMember() {
        CreateStudyDTO dto = CreateStudyDTO.builder()
                .title("New Study")
                .build();

        when(userRepository.findByUsername("engineer1")).thenReturn(testUser);
        when(studyRepository.save(any(Study.class))).thenAnswer(inv -> {
            Study s = inv.getArgument(0);
            s.setId(22L);
            return s;
        });
        when(studyVersionRepository.save(any(StudyVersion.class))).thenAnswer(inv -> inv.getArgument(0));

        studyService.createStudy(dto, "engineer1");

        ArgumentCaptor<StudyMember> memberCaptor = ArgumentCaptor.forClass(StudyMember.class);
        verify(studyMemberRepository).save(memberCaptor.capture());

        StudyMember ownerMember = memberCaptor.getValue();
        assertEquals(22L, ownerMember.getStudy().getId());
        assertEquals("engineer1", ownerMember.getUser().getUsername());
        assertEquals(StudyMemberRole.ENGINEER, ownerMember.getRole());
        assertEquals("engineer1", ownerMember.getAddedBy().getUsername());
        assertNotNull(ownerMember.getAddedAt());
    }

    @Test
    void createStudy_withNoSections_shouldSucceed() {
        CreateStudyDTO dto = CreateStudyDTO.builder()
                .title("Empty Study")
                .sections(null)
                .build();

        when(userRepository.findByUsername("engineer1")).thenReturn(testUser);
        when(studyRepository.save(any(Study.class))).thenAnswer(inv -> {
            Study s = inv.getArgument(0);
            s.setId(21L);
            return s;
        });
        when(studyVersionRepository.save(any(StudyVersion.class))).thenAnswer(inv -> inv.getArgument(0));

        StudyResponse response = studyService.createStudy(dto, "engineer1");

        assertNotNull(response);
        assertEquals("Empty Study", response.getTitle());
        assertTrue(response.getSections().isEmpty());
    }

    @Test
    void createStudy_userNotFound_shouldThrow() {
        CreateStudyDTO dto = CreateStudyDTO.builder().title("X").build();
        when(userRepository.findByUsername("ghost")).thenReturn(null);

        assertThrows(ResourceNotFoundException.class,
                () -> studyService.createStudy(dto, "ghost"));
    }

    // ─── getStudiesByUser ────────────────────────────────────────

    @Test
    void getStudiesByUser_shouldReturnList() {
        Study memberStudy = Study.builder()
            .id(11L)
            .title("Member Study")
            .user(User.builder().id(2L).username("owner2").build())
            .updatedAt(Instant.now().plusSeconds(60))
            .isArchived(false)
            .sections(new ArrayList<>())
            .studyTemplates(new ArrayList<>())
            .build();

        when(userRepository.findByUsername("engineer1")).thenReturn(testUser);
        when(studyRepository.findByUserAndIsArchivedFalse(testUser))
                .thenReturn(List.of(testStudy));
        when(studyRepository.findMemberStudiesByUserIdAndIsArchivedFalse(testUser.getId()))
            .thenReturn(List.of(memberStudy));

        List<StudyResponse> result = studyService.getStudiesByUser("engineer1");

        assertEquals(2, result.size());
        Set<String> titles = result.stream().map(StudyResponse::getTitle).collect(java.util.stream.Collectors.toSet());
        assertTrue(titles.contains("Test Study"));
        assertTrue(titles.contains("Member Study"));
    }

    @Test
    void getStudiesByUser_userNotFound_shouldThrow() {
        when(userRepository.findByUsername("ghost")).thenReturn(null);

        assertThrows(ResourceNotFoundException.class,
                () -> studyService.getStudiesByUser("ghost"));
    }

        @Test
        void getStudiesForReview_managerShouldReturnOnlyInReviewStudies() {
        User manager = User.builder()
            .id(5L)
            .username("manager1")
            .roles(Set.of(UserRole.MANAGER))
            .build();

        Study inReviewStudy = Study.builder()
            .id(30L)
            .title("Review Me")
            .status(StudyStatus.IN_REVIEW)
            .user(testUser)
            .updatedAt(Instant.now())
            .isArchived(false)
            .sections(new ArrayList<>())
            .studyTemplates(new ArrayList<>())
            .build();

        when(userRepository.findByUsername("manager1")).thenReturn(manager);
        when(studyRepository.findInReviewStudiesForManager(5L)).thenReturn(List.of(inReviewStudy));

        List<StudyResponse> response = studyService.getStudiesForReview("manager1");

        assertEquals(1, response.size());
        assertEquals("Review Me", response.get(0).getTitle());
        }

        @Test
        void getStudiesForReview_nonManagerShouldThrowAccessDenied() {
        User nonManager = User.builder()
            .id(6L)
            .username("engineer2")
            .roles(Set.of(UserRole.ENGINEER))
            .build();

        when(userRepository.findByUsername("engineer2")).thenReturn(nonManager);

        assertThrows(AccessDeniedException.class,
            () -> studyService.getStudiesForReview("engineer2"));
        }

    // ─── getStudyById ────────────────────────────────────────────

    @Test
    void getStudyById_shouldReturnStudy() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));

        StudyResponse response = studyService.getStudyById(10L, "engineer1");

        assertEquals(10L, response.getId());
        assertEquals("Test Study", response.getTitle());
    }

    @Test
    void getStudyById_notFound_shouldThrow() {
        when(studyRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> studyService.getStudyById(999L, "engineer1"));
    }

    @Test
    void getStudyById_wrongUser_shouldThrowAccessDenied() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(userRepository.findByUsername("otherUser")).thenReturn(User.builder().id(99L).username("otherUser").build());
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 99L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> studyService.getStudyById(10L, "otherUser"));
    }

    @Test
    void getStudyById_memberUser_shouldReturnStudy() {
        User member = User.builder().id(2L).username("member1").build();
        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(userRepository.findByUsername("member1")).thenReturn(member);
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 2L)).thenReturn(true);

        StudyResponse response = studyService.getStudyById(10L, "member1");

        assertEquals(10L, response.getId());
    }

        @Test
        void getStudyForReview_managerMemberInReview_shouldReturnStudy() {
        User manager = User.builder()
            .id(5L)
            .username("manager1")
            .roles(Set.of(UserRole.MANAGER))
            .build();
        testStudy.setStatus(StudyStatus.IN_REVIEW);

        Section liveSection = Section.builder()
            .id(1L)
            .title("Live Title")
            .content("Live Content")
            .orderNumber(1)
            .isGeneratedByAI(false)
            .study(testStudy)
            .build();
        testStudy.setSections(new ArrayList<>(List.of(liveSection)));

        StudyVersion frozenVersion = StudyVersion.builder()
            .id(101L)
            .majorVersion(1)
            .minorVersion(2)
            .isDraft(false)
            .contentSnapshot(new StudySnapshot(
                "Frozen Title",
                "Frozen Objectives",
                "Frozen Tech",
                "Frozen Constraints",
                "Frozen Stakeholders",
                List.of(new StudySnapshot.SectionSnapshot(1L, "Frozen Section", "Frozen Content", 1, false))
            ))
            .study(testStudy)
            .build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(userRepository.findByUsername("manager1")).thenReturn(manager);
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 5L)).thenReturn(true);
        when(studyVersionRepository.findLatestFrozenByStudyId(10L)).thenReturn(Optional.of(frozenVersion));

        StudyResponse response = studyService.getStudyForReview(10L, "manager1");

        assertEquals(10L, response.getId());
        assertEquals("Frozen Title", response.getTitle());
        assertEquals(1, response.getSections().size());
        assertEquals("Frozen Content", response.getSections().get(0).getContent());
        }

        @Test
        void approveStudyForReview_shouldSetCompletedAndPublishEvent() {
        User manager = User.builder()
            .id(5L)
            .username("manager1")
            .roles(Set.of(UserRole.MANAGER))
            .build();
        testStudy.setStatus(StudyStatus.IN_REVIEW);

        // Approve/reject now stamp the reviewed frozen version too — stub the lookup + save.
        StudyVersion frozenVersion = StudyVersion.builder()
            .id(101L)
            .majorVersion(1)
            .minorVersion(0)
            .isDraft(false)
            .study(testStudy)
            .build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(userRepository.findByUsername("manager1")).thenReturn(manager);
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 5L)).thenReturn(true);
        when(studyVersionRepository.findLatestFrozenByStudyId(10L)).thenReturn(Optional.of(frozenVersion));
        when(studyVersionRepository.save(any(StudyVersion.class))).thenAnswer(inv -> inv.getArgument(0));
        when(studyRepository.save(any(Study.class))).thenAnswer(inv -> inv.getArgument(0));

        studyService.approveStudyForReview(10L, "manager1");

        // Approving locks the study (COMPLETED) and stamps the version as APPROVED.
        assertEquals(StudyStatus.COMPLETED, testStudy.getStatus());
        assertEquals(VersionReviewStatus.APPROVED, frozenVersion.getReviewStatus());
        assertEquals(manager, frozenVersion.getReviewedBy());
        verify(eventPublisher).publishEvent(any(StudyReviewDecisionEvent.class));
        }

        @Test
        void rejectStudyForReview_shouldSetDraftAndPublishEvent() {
        User manager = User.builder()
            .id(5L)
            .username("manager1")
            .roles(Set.of(UserRole.MANAGER))
            .build();
        testStudy.setStatus(StudyStatus.IN_REVIEW);

        StudyVersion frozenVersion = StudyVersion.builder()
            .id(101L)
            .majorVersion(1)
            .minorVersion(0)
            .isDraft(false)
            .study(testStudy)
            .build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(userRepository.findByUsername("manager1")).thenReturn(manager);
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 5L)).thenReturn(true);
        when(studyVersionRepository.findLatestFrozenByStudyId(10L)).thenReturn(Optional.of(frozenVersion));
        when(studyVersionRepository.save(any(StudyVersion.class))).thenAnswer(inv -> inv.getArgument(0));
        when(studyRepository.save(any(Study.class))).thenAnswer(inv -> inv.getArgument(0));

        studyService.rejectStudyForReview(10L, "Need more details", "manager1");

        // Rejecting sends the study back to DRAFT (so the engineer can fix + resubmit) and
        // stamps the version as REJECTED with the trimmed reason.
        assertEquals(StudyStatus.DRAFT, testStudy.getStatus());
        assertEquals(VersionReviewStatus.REJECTED, frozenVersion.getReviewStatus());
        assertEquals("Need more details", frozenVersion.getReviewReason());
        assertEquals(manager, frozenVersion.getReviewedBy());
        verify(eventPublisher).publishEvent(any(StudyReviewDecisionEvent.class));
        }

        @Test
        void rejectStudyForReview_blankReasonShouldThrow() {
        User manager = User.builder()
            .id(5L)
            .username("manager1")
            .roles(Set.of(UserRole.MANAGER))
            .build();
        testStudy.setStatus(StudyStatus.IN_REVIEW);

        assertThrows(IllegalArgumentException.class,
            () -> studyService.rejectStudyForReview(10L, "  ", "manager1"));
        }

        @Test
        void getStudyForReview_nonMemberManager_shouldThrowAccessDenied() {
        User manager = User.builder()
            .id(5L)
            .username("manager1")
            .roles(Set.of(UserRole.MANAGER))
            .build();
        testStudy.setStatus(StudyStatus.IN_REVIEW);

        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(userRepository.findByUsername("manager1")).thenReturn(manager);
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 5L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
            () -> studyService.getStudyForReview(10L, "manager1"));
        }

        @Test
        void getStudyForReview_notInReview_shouldThrowAccessDenied() {
        User manager = User.builder()
            .id(5L)
            .username("manager1")
            .roles(Set.of(UserRole.MANAGER))
            .build();
        testStudy.setStatus(StudyStatus.DRAFT);

        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(userRepository.findByUsername("manager1")).thenReturn(manager);
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 5L)).thenReturn(true);

        assertThrows(AccessDeniedException.class,
            () -> studyService.getStudyForReview(10L, "manager1"));
        }

        @Test
        void getStudyForReview_notFound_shouldThrow() {
        when(studyRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
            () -> studyService.getStudyForReview(999L, "manager1"));
        }

    // ─── updateStudy ─────────────────────────────────────────────

    @Test
    void updateStudy_shouldUpdateFields() {
        UpdateStudyDTO dto = UpdateStudyDTO.builder()
                .title("Updated Title")
                .objectives("New Objectives")
                .build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(studyRepository.save(any(Study.class))).thenAnswer(inv -> inv.getArgument(0));

        StudyResponse response = studyService.updateStudy(10L, dto, "engineer1");

        assertEquals("Updated Title", response.getTitle());
        assertEquals("New Objectives", response.getObjectives());
        // unchanged fields should remain
        assertEquals("Java, Spring", response.getTechnologies());
    }

    @Test
    void updateStudy_wrongUser_shouldThrow() {
        UpdateStudyDTO dto = UpdateStudyDTO.builder().title("X").build();
        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(userRepository.findByUsername("otherUser")).thenReturn(User.builder().id(99L).username("otherUser").build());
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 99L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> studyService.updateStudy(10L, dto, "otherUser"));
    }

    @Test
    void updateStudy_member_shouldSucceed() {
        UpdateStudyDTO dto = UpdateStudyDTO.builder().title("Member Updated").build();
        User member = User.builder().id(2L).username("member1").build();
        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(userRepository.findByUsername("member1")).thenReturn(member);
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 2L)).thenReturn(true);
        when(studyRepository.save(any(Study.class))).thenAnswer(inv -> inv.getArgument(0));

        StudyResponse response = studyService.updateStudy(10L, dto, "member1");

        assertEquals("Member Updated", response.getTitle());
    }

    @Test
    void updateStudy_partialUpdate_shouldNotOverwriteNulls() {
        UpdateStudyDTO dto = UpdateStudyDTO.builder()
                .title("Only Title")
                .build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(studyRepository.save(any(Study.class))).thenAnswer(inv -> inv.getArgument(0));

        StudyResponse response = studyService.updateStudy(10L, dto, "engineer1");

        assertEquals("Only Title", response.getTitle());
        assertEquals("Budget", response.getConstraints()); // unchanged
    }

    // ─── updateStudyStatus ───────────────────────────────────────

    @Test
    void updateStudyStatus_shouldChangeStatus() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(studyRepository.save(any(Study.class))).thenAnswer(inv -> inv.getArgument(0));

        StudyResponse response = studyService.updateStudyStatus(10L, StudyStatus.IN_REVIEW, "engineer1");

        assertEquals(StudyStatus.IN_REVIEW, response.getStatus());
    }

    @Test
    void updateStudyStatus_wrongUser_shouldThrow() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(userRepository.findByUsername("otherUser")).thenReturn(User.builder().id(99L).username("otherUser").build());
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 99L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> studyService.updateStudyStatus(10L, StudyStatus.APPROVED, "otherUser"));
    }

    @Test
    void submitStudy_owner_shouldSetInReview() {
        StudyVersion draftVersion = StudyVersion.builder()
                .id(1L).majorVersion(1).minorVersion(1).isDraft(true).build();
        SubmitStudyDTO submitDto = SubmitStudyDTO.builder()
                .versionType(SubmitStudyDTO.VersionType.MINOR)
                .changesSummary("Updated content")
                .build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(userRepository.findByUsername("engineer1")).thenReturn(testUser);
        when(studyVersionRepository.findDraftByStudyId(10L)).thenReturn(Optional.of(draftVersion));
        when(studyVersionRepository.save(any(StudyVersion.class))).thenAnswer(inv -> inv.getArgument(0));
        when(studyRepository.save(any(Study.class))).thenAnswer(inv -> inv.getArgument(0));

        studyService.submitStudy(10L, submitDto, "engineer1");

        assertEquals(StudyStatus.IN_REVIEW, testStudy.getStatus());
        verify(studyRepository).save(testStudy);
        // Verify that save is called twice: once to freeze draft, once for new draft
        verify(studyVersionRepository, times(2)).save(any(StudyVersion.class));
        verify(eventPublisher).publishEvent(any(StudySubmittedEvent.class));
    }

    @Test
    void submitStudy_member_shouldSetInReview() {
        User member = User.builder().id(2L).username("member1").build();
        StudyVersion draftVersion = StudyVersion.builder()
                .id(1L).majorVersion(1).minorVersion(1).isDraft(true).build();
        SubmitStudyDTO submitDto = SubmitStudyDTO.builder()
                .versionType(SubmitStudyDTO.VersionType.MINOR)
                .changesSummary("Updated content")
                .build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(userRepository.findByUsername("member1")).thenReturn(member);
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 2L)).thenReturn(true);
        when(studyVersionRepository.findDraftByStudyId(10L)).thenReturn(Optional.of(draftVersion));
        when(studyVersionRepository.save(any(StudyVersion.class))).thenAnswer(inv -> inv.getArgument(0));
        when(studyRepository.save(any(Study.class))).thenAnswer(inv -> inv.getArgument(0));

        studyService.submitStudy(10L, submitDto, "member1");

        assertEquals(StudyStatus.IN_REVIEW, testStudy.getStatus());
        verify(studyRepository).save(testStudy);
        verify(studyVersionRepository, times(2)).save(any(StudyVersion.class));
        verify(eventPublisher).publishEvent(any(StudySubmittedEvent.class));
    }

    @Test
    void submitStudy_notFound_shouldThrow() {
        SubmitStudyDTO submitDto = SubmitStudyDTO.builder()
                .versionType(SubmitStudyDTO.VersionType.MINOR)
                .changesSummary("Updated content")
                .build();

        when(studyRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> studyService.submitStudy(999L, submitDto, "engineer1"));
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void submitStudy_nonMember_shouldThrowAccessDenied() {
        SubmitStudyDTO submitDto = SubmitStudyDTO.builder()
                .versionType(SubmitStudyDTO.VersionType.MINOR)
                .changesSummary("Updated content")
                .build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(userRepository.findByUsername("otherUser")).thenReturn(User.builder().id(99L).username("otherUser").build());
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 99L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> studyService.submitStudy(10L, submitDto, "otherUser"));
        verifyNoInteractions(eventPublisher);
    }

    // ─── archiveStudy ────────────────────────────────────────────

    @Test
    void archiveStudy_shouldSetArchivedTrue() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(studyRepository.save(any(Study.class))).thenAnswer(inv -> inv.getArgument(0));

        studyService.archiveStudy(10L, "engineer1");

        assertTrue(testStudy.isArchived());
        verify(studyRepository).save(testStudy);
    }

    @Test
    void archiveStudy_wrongUser_shouldThrow() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(userRepository.findByUsername("otherUser")).thenReturn(User.builder().id(99L).username("otherUser").build());
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 99L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> studyService.archiveStudy(10L, "otherUser"));
    }

    // ─── deleteStudy ─────────────────────────────────────────────

    @Test
    void deleteStudy_shouldDelete() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));

        studyService.deleteStudy(10L, "engineer1");

        verify(studyRepository).delete(testStudy);
    }

    @Test
    void deleteStudy_notFound_shouldThrow() {
        when(studyRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> studyService.deleteStudy(999L, "engineer1"));
    }

    @Test
    void deleteStudy_wrongUser_shouldThrow() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));

        assertThrows(AccessDeniedException.class,
                () -> studyService.deleteStudy(10L, "otherUser"));
    }

    @Test
    void deleteStudy_memberShouldStillThrow() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));

        assertThrows(AccessDeniedException.class,
                () -> studyService.deleteStudy(10L, "member1"));
    }

    // ─── response mapping ────────────────────────────────────────

    @Test
    void responseMapping_shouldMapSectionsCorrectly() {
        Section section = Section.builder()
                .id(1L)
                .title("Section 1")
                .content("Content")
                .orderNumber(1)
                .isGeneratedByAI(true)
                .createdAt(Instant.parse("2026-01-01T00:00:00Z"))
                .updatedAt(Instant.parse("2026-01-02T00:00:00Z"))
                .study(testStudy)
                .build();
        testStudy.getSections().add(section);

        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));

        StudyResponse response = studyService.getStudyById(10L, "engineer1");

        assertEquals(1, response.getSections().size());
        assertEquals("Section 1", response.getSections().get(0).getTitle());
        assertEquals(1, response.getSections().get(0).getOrderNumber());
        assertTrue(response.getSections().get(0).isGeneratedByAI());
        assertEquals(10L, response.getSections().get(0).getStudyId());
    }
}
