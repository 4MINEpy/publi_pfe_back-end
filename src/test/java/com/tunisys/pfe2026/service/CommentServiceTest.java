package com.tunisys.pfe2026.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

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
import com.tunisys.pfe2026.exception.AccessDeniedException;
import com.tunisys.pfe2026.exception.ResourceNotFoundException;
import com.tunisys.pfe2026.repository.CommentRepository;
import com.tunisys.pfe2026.repository.StudyMemberRepository;
import com.tunisys.pfe2026.repository.StudyRepository;
import com.tunisys.pfe2026.repository.StudyVersionRepository;
import com.tunisys.pfe2026.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock
    private CommentRepository commentRepository;
    @Mock
    private StudyRepository studyRepository;
    @Mock
    private StudyVersionRepository studyVersionRepository;
    @Mock
    private StudyMemberRepository studyMemberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private CommentService commentService;

    private User manager;
    private User engineer;
    private Study study;
    private StudyVersion version;

    @BeforeEach
    void setUp() {
        manager = User.builder().id(10L).username("manager1").roles(Set.of(UserRole.MANAGER)).build();
        engineer = User.builder().id(11L).username("engineer1").roles(Set.of(UserRole.ENGINEER)).build();
        study = Study.builder().id(50L).title("Payments").status(StudyStatus.IN_REVIEW).isArchived(false).build();
        version = StudyVersion.builder()
                .id(80L)
                .study(study)
                .contentSnapshot(new StudySnapshot(
                        "Title",
                        "Objectives",
                        "Tech",
                        "Constraints",
                        "Stakeholders",
                        List.of(new StudySnapshot.SectionSnapshot(201L, "S1", "C1", 1, false))))
                .build();
    }

    @Test
    void createComment_shouldPersistAndReturnResponse() {
        CreateCommentDTO dto = CreateCommentDTO.builder().content("Looks good").sectionSnapshotId(201L).build();

        when(userRepository.findByUsername("manager1")).thenReturn(manager);
        when(studyRepository.findById(50L)).thenReturn(Optional.of(study));
        when(studyMemberRepository.existsByStudyIdAndUserId(50L, 10L)).thenReturn(true);
        when(studyVersionRepository.findById(80L)).thenReturn(Optional.of(version));
        when(commentRepository.save(any(Comment.class))).thenAnswer(inv -> {
            Comment c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });

        CommentResponse response = commentService.createComment(50L, 80L, dto, "manager1");

        assertEquals(1L, response.getId());
        assertEquals("Looks good", response.getContent());
        assertEquals(201L, response.getSectionSnapshotId());
        verify(commentRepository).save(any(Comment.class));
        verify(eventPublisher).publishEvent(any(Object.class));
    }

    @Test
    void createComment_nonManagerShouldThrow() {
        CreateCommentDTO dto = CreateCommentDTO.builder().content("Nope").sectionSnapshotId(201L).build();
        when(userRepository.findByUsername("engineer1")).thenReturn(engineer);

        assertThrows(AccessDeniedException.class,
                () -> commentService.createComment(50L, 80L, dto, "engineer1"));
    }

    @Test
    void createComment_invalidSnapshotSectionShouldThrow() {
        CreateCommentDTO dto = CreateCommentDTO.builder().content("Looks good").sectionSnapshotId(999L).build();

        when(userRepository.findByUsername("manager1")).thenReturn(manager);
        when(studyRepository.findById(50L)).thenReturn(Optional.of(study));
        when(studyMemberRepository.existsByStudyIdAndUserId(50L, 10L)).thenReturn(true);
        when(studyVersionRepository.findById(80L)).thenReturn(Optional.of(version));

        assertThrows(ResourceNotFoundException.class,
                () -> commentService.createComment(50L, 80L, dto, "manager1"));
        verify(commentRepository, never()).save(any(Comment.class));
    }

    @Test
    void getComments_memberShouldSucceed() {
        Comment c = Comment.builder()
                .id(2L)
                .content("Please clarify")
                .createdAt(Instant.now())
                .user(manager)
                .studyVersion(version)
                .sectionSnapshotId(201L)
                .build();

        when(userRepository.findByUsername("engineer1")).thenReturn(engineer);
        when(studyMemberRepository.existsByStudyIdAndUserId(50L, 11L)).thenReturn(true);
        when(studyVersionRepository.findById(80L)).thenReturn(Optional.of(version));
        when(commentRepository.findByStudyVersionIdOrderByCreatedAtAsc(80L)).thenReturn(List.of(c));

        List<CommentResponse> responses = commentService.getComments(50L, 80L, null, "engineer1");

        assertEquals(1, responses.size());
        assertEquals("Please clarify", responses.get(0).getContent());
    }

    @Test
    void updateComment_nonAuthorShouldThrow() {
        User otherManager = User.builder().id(12L).username("manager2").roles(Set.of(UserRole.MANAGER)).build();
        Comment c = Comment.builder().id(3L).content("x").user(otherManager).studyVersion(version).sectionSnapshotId(201L).build();

        when(userRepository.findByUsername("manager1")).thenReturn(manager);
        when(studyRepository.findById(50L)).thenReturn(Optional.of(study));
        when(studyMemberRepository.existsByStudyIdAndUserId(50L, 10L)).thenReturn(true);
        when(studyVersionRepository.findById(80L)).thenReturn(Optional.of(version));
        when(commentRepository.findByIdAndStudyVersionId(3L, 80L)).thenReturn(Optional.of(c));

        assertThrows(AccessDeniedException.class,
                () -> commentService.updateComment(50L, 80L, 3L, UpdateCommentDTO.builder().content("new").build(), "manager1"));
    }
}