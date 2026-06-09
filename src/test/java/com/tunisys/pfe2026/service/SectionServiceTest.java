package com.tunisys.pfe2026.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tunisys.pfe2026.dto.CreateSectionDTO;
import com.tunisys.pfe2026.dto.SectionResponse;
import com.tunisys.pfe2026.dto.UpdateSectionDTO;
import com.tunisys.pfe2026.entity.Section;
import com.tunisys.pfe2026.entity.Study;
import com.tunisys.pfe2026.entity.StudyStatus;
import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.exception.AccessDeniedException;
import com.tunisys.pfe2026.exception.ResourceNotFoundException;
import com.tunisys.pfe2026.repository.SectionRepository;
import com.tunisys.pfe2026.repository.SectionEditRepository;
import com.tunisys.pfe2026.repository.StudyMemberRepository;
import com.tunisys.pfe2026.repository.StudyRepository;
import com.tunisys.pfe2026.repository.StudyVersionRepository;
import com.tunisys.pfe2026.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
public class SectionServiceTest {

    @Mock
    private SectionRepository sectionRepository;

    @Mock
    private StudyRepository studyRepository;

    @Mock
    private StudyMemberRepository studyMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private StudyService studyService;

    @Mock
    private StudyVersionRepository studyVersionRepository;

    @Mock
    private SectionEditRepository sectionEditRepository;

    @InjectMocks
    private SectionService sectionService;

    private User testUser;
    private Study testStudy;
    private Section testSection;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L)
                .username("engineer1")
                .build();

        testStudy = Study.builder()
                .id(10L)
                .title("Test Study")
                .status(StudyStatus.DRAFT)
                .user(testUser)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .isArchived(false)
                .sections(new ArrayList<>())
                .studyTemplates(new ArrayList<>())
                .build();

        testSection = Section.builder()
                .id(100L)
                .title("Section 1")
                .content("Some content")
                .orderNumber(1)
                .isGeneratedByAI(false)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .study(testStudy)
                .build();

            lenient().when(studyVersionRepository.findDraftByStudyId(anyLong())).thenReturn(Optional.empty());
    }

    // ─── addSection ──────────────────────────────────────────────

    @Test
    void addSection_shouldCreateAndReturnSection() {
        CreateSectionDTO dto = CreateSectionDTO.builder()
                .title("New Section")
                .content("Content here")
                .orderNumber(2)
                .isGeneratedByAI(true)
                .build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(sectionRepository.save(any(Section.class))).thenAnswer(inv -> {
            Section s = inv.getArgument(0);
            s.setId(101L);
            return s;
        });

        SectionResponse response = sectionService.addSection(10L, dto, "engineer1");

        assertNotNull(response);
        assertEquals("New Section", response.getTitle());
        assertEquals("Content here", response.getContent());
        assertEquals(2, response.getOrderNumber());
        assertTrue(response.isGeneratedByAI());
        verify(sectionRepository).save(any(Section.class));
    }

    @Test
    void addSection_studyNotFound_shouldThrow() {
        CreateSectionDTO dto = CreateSectionDTO.builder().title("X").build();
        when(studyRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> sectionService.addSection(999L, dto, "engineer1"));
    }

    @Test
    void addSection_wrongUser_shouldThrow() {
        CreateSectionDTO dto = CreateSectionDTO.builder().title("X").build();
        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(userRepository.findByUsername("otherUser")).thenReturn(User.builder().id(99L).username("otherUser").build());
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 99L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> sectionService.addSection(10L, dto, "otherUser"));
    }

    @Test
    void addSection_memberUser_shouldSucceed() {
        CreateSectionDTO dto = CreateSectionDTO.builder()
                .title("Member Section")
                .content("Member content")
                .orderNumber(3)
                .isGeneratedByAI(false)
                .build();
        User member = User.builder().id(2L).username("member1").build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(userRepository.findByUsername("member1")).thenReturn(member);
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 2L)).thenReturn(true);
        when(sectionRepository.save(any(Section.class))).thenAnswer(inv -> {
            Section s = inv.getArgument(0);
            s.setId(103L);
            return s;
        });

        SectionResponse response = sectionService.addSection(10L, dto, "member1");

        assertEquals("Member Section", response.getTitle());
    }

    @Test
    void addSection_nullIsGeneratedByAI_shouldDefaultToFalse() {
        CreateSectionDTO dto = CreateSectionDTO.builder()
                .title("Sec")
                .content("C")
                .orderNumber(1)
                .isGeneratedByAI(null)
                .build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(sectionRepository.save(any(Section.class))).thenAnswer(inv -> {
            Section s = inv.getArgument(0);
            s.setId(102L);
            return s;
        });

        SectionResponse response = sectionService.addSection(10L, dto, "engineer1");

        assertFalse(response.isGeneratedByAI());
    }

    // ─── getSectionsByStudy ──────────────────────────────────────

    @Test
    void getSectionsByStudy_shouldReturnOrderedSections() {
        Section section2 = Section.builder()
                .id(101L)
                .title("Section 2")
                .content("Content 2")
                .orderNumber(2)
                .isGeneratedByAI(false)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .study(testStudy)
                .build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(sectionRepository.findByStudyIdOrderByOrderNumberAsc(10L))
                .thenReturn(List.of(testSection, section2));

        List<SectionResponse> result = sectionService.getSectionsByStudy(10L, "engineer1");

        assertEquals(2, result.size());
        assertEquals("Section 1", result.get(0).getTitle());
        assertEquals("Section 2", result.get(1).getTitle());
    }

    @Test
    void getSectionsByStudy_wrongUser_shouldThrow() {
        when(studyRepository.findById(10L)).thenReturn(Optional.of(testStudy));
        when(userRepository.findByUsername("otherUser")).thenReturn(User.builder().id(99L).username("otherUser").build());
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 99L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> sectionService.getSectionsByStudy(10L, "otherUser"));
    }

    @Test
    void getSectionsByStudy_studyNotFound_shouldThrow() {
        when(studyRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> sectionService.getSectionsByStudy(999L, "engineer1"));
    }

    // ─── getSectionById ──────────────────────────────────────────

    @Test
    void getSectionById_shouldReturnSection() {
        when(sectionRepository.findById(100L)).thenReturn(Optional.of(testSection));

        SectionResponse response = sectionService.getSectionById(100L, "engineer1");

        assertEquals(100L, response.getId());
        assertEquals("Section 1", response.getTitle());
        assertEquals(10L, response.getStudyId());
    }

    @Test
    void getSectionById_notFound_shouldThrow() {
        when(sectionRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> sectionService.getSectionById(999L, "engineer1"));
    }

    @Test
    void getSectionById_wrongUser_shouldThrow() {
        when(sectionRepository.findById(100L)).thenReturn(Optional.of(testSection));
        when(userRepository.findByUsername("otherUser")).thenReturn(User.builder().id(99L).username("otherUser").build());
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 99L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> sectionService.getSectionById(100L, "otherUser"));
    }

    // ─── updateSection ───────────────────────────────────────────

    @Test
    void updateSection_shouldUpdateAllFields() {
        UpdateSectionDTO dto = UpdateSectionDTO.builder()
                .title("Updated Title")
                .content("Updated Content")
                .orderNumber(5)
                .build();

        when(sectionRepository.findById(100L)).thenReturn(Optional.of(testSection));
        when(sectionRepository.save(any(Section.class))).thenAnswer(inv -> inv.getArgument(0));

        SectionResponse response = sectionService.updateSection(100L, dto, "engineer1");

        assertEquals("Updated Title", response.getTitle());
        assertEquals("Updated Content", response.getContent());
        assertEquals(5, response.getOrderNumber());
    }

    @Test
    void updateSection_partialUpdate_shouldNotOverwriteNulls() {
        UpdateSectionDTO dto = UpdateSectionDTO.builder()
                .title("Only Title")
                .build();

        when(sectionRepository.findById(100L)).thenReturn(Optional.of(testSection));
        when(sectionRepository.save(any(Section.class))).thenAnswer(inv -> inv.getArgument(0));

        SectionResponse response = sectionService.updateSection(100L, dto, "engineer1");

        assertEquals("Only Title", response.getTitle());
        assertEquals("Some content", response.getContent()); // unchanged
        assertEquals(1, response.getOrderNumber()); // unchanged
    }

    @Test
    void updateSection_wrongUser_shouldThrow() {
        UpdateSectionDTO dto = UpdateSectionDTO.builder().title("X").build();
        when(sectionRepository.findById(100L)).thenReturn(Optional.of(testSection));
        when(userRepository.findByUsername("otherUser")).thenReturn(User.builder().id(99L).username("otherUser").build());
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 99L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> sectionService.updateSection(100L, dto, "otherUser"));
    }

    @Test
    void updateSection_notFound_shouldThrow() {
        UpdateSectionDTO dto = UpdateSectionDTO.builder().title("X").build();
        when(sectionRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> sectionService.updateSection(999L, dto, "engineer1"));
    }

    // ─── deleteSection ───────────────────────────────────────────

    @Test
    void deleteSection_shouldDelete() {
        when(sectionRepository.findById(100L)).thenReturn(Optional.of(testSection));

        sectionService.deleteSection(100L, "engineer1");

        verify(sectionRepository).delete(testSection);
    }

    @Test
    void deleteSection_notFound_shouldThrow() {
        when(sectionRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> sectionService.deleteSection(999L, "engineer1"));
    }

    @Test
    void deleteSection_wrongUser_shouldThrow() {
        when(sectionRepository.findById(100L)).thenReturn(Optional.of(testSection));
        when(userRepository.findByUsername("otherUser")).thenReturn(User.builder().id(99L).username("otherUser").build());
        when(studyMemberRepository.existsByStudyIdAndUserId(10L, 99L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> sectionService.deleteSection(100L, "otherUser"));
    }
}
