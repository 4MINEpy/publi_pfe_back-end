package com.tunisys.pfe2026.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tunisys.pfe2026.dto.CreateTemplateDTO;
import com.tunisys.pfe2026.dto.TemplateResponse;
import com.tunisys.pfe2026.entity.Template;
import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.exception.ResourceNotFoundException;
import com.tunisys.pfe2026.repository.TemplateRepository;
import com.tunisys.pfe2026.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
public class TemplateServiceTest {

    @Mock
    private TemplateRepository templateRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TemplateService templateService;

    private User testUser;
    private Template testTemplate;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L)
                .username("engineer1")
                .build();

        testTemplate = Template.builder()
                .id(10L)
                .name("Standard Template")
                .description("A standard feasibility template")
                .structure(Map.of("sections", List.of("intro", "analysis")))
                .shared(false)
                .isArchived(false)
                .user(testUser)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .studyTemplates(new ArrayList<>())
                .build();
    }

    // ─── createTemplate ──────────────────────────────────────────

    @Test
    void createTemplate_shouldCreateAndReturnTemplate() {
        CreateTemplateDTO dto = CreateTemplateDTO.builder()
                .name("New Template")
                .description("Description")
                .structure(Map.of("key", "value"))
                .shared(true)
                .build();

        when(userRepository.findByUsername("engineer1")).thenReturn(testUser);
        when(templateRepository.save(any(Template.class))).thenAnswer(inv -> {
            Template t = inv.getArgument(0);
            t.setId(20L);
            return t;
        });

        TemplateResponse response = templateService.createTemplate(dto, "engineer1", false);

        assertNotNull(response);
        assertEquals("New Template", response.getName());
        assertEquals("Description", response.getDescription());
        assertTrue(response.getShared());
        assertFalse(response.getArchived());
        verify(templateRepository).save(any(Template.class));
    }

    @Test
    void createTemplate_userNotFound_shouldThrow() {
        CreateTemplateDTO dto = CreateTemplateDTO.builder()
                .name("Template")
                .build();

        when(userRepository.findByUsername("ghost")).thenReturn(null);

        assertThrows(ResourceNotFoundException.class,
                () -> templateService.createTemplate(dto, "ghost", false));
    }

    @Test
    void createTemplate_shouldSetTimestamps() {
        CreateTemplateDTO dto = CreateTemplateDTO.builder()
                .name("T")
                .description("D")
                .structure(Map.of())
                .shared(false)
                .build();

        when(userRepository.findByUsername("engineer1")).thenReturn(testUser);
        when(templateRepository.save(any(Template.class))).thenAnswer(inv -> inv.getArgument(0));

        TemplateResponse response = templateService.createTemplate(dto, "engineer1", false);

        assertNotNull(response.getCreatedAt());
        assertNotNull(response.getUpdatedAt());
    }

    // ─── getTemplates ────────────────────────────────────────────

    @Test
    void getTemplates_shouldReturnUserAndSharedTemplates() {
        Template sharedTemplate = Template.builder()
                .id(11L)
                .name("Shared Template")
                .description("Shared desc")
                .structure(Map.of())
                .shared(true)
                .isArchived(false)
                .user(User.builder().id(2L).username("admin").build())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .studyTemplates(new ArrayList<>())
                .build();

        when(userRepository.findByUsername("engineer1")).thenReturn(testUser);
        when(templateRepository.findByUserAndIsArchivedFalse(testUser))
                .thenReturn(new ArrayList<>(List.of(testTemplate)));
        when(templateRepository.findBySharedTrueAndIsArchivedFalse())
                .thenReturn(List.of(sharedTemplate));

        List<TemplateResponse> result = templateService.getTemplates("engineer1");

        assertEquals(2, result.size());
    }

    @Test
    void getTemplates_userNotFound_shouldThrow() {
        when(userRepository.findByUsername("ghost")).thenReturn(null);

        assertThrows(ResourceNotFoundException.class,
                () -> templateService.getTemplates("ghost"));
    }

    @Test
    void getTemplates_noTemplates_shouldReturnEmptyList() {
        when(userRepository.findByUsername("engineer1")).thenReturn(testUser);
        when(templateRepository.findByUserAndIsArchivedFalse(testUser))
                .thenReturn(new ArrayList<>());
        when(templateRepository.findBySharedTrueAndIsArchivedFalse())
                .thenReturn(Collections.emptyList());

        List<TemplateResponse> result = templateService.getTemplates("engineer1");

        assertTrue(result.isEmpty());
    }

    // ─── response mapping ────────────────────────────────────────

    @Test
    void responseMapping_shouldMapAllFields() {
        when(userRepository.findByUsername("engineer1")).thenReturn(testUser);
        when(templateRepository.findByUserAndIsArchivedFalse(testUser))
                .thenReturn(new ArrayList<>(List.of(testTemplate)));
        when(templateRepository.findBySharedTrueAndIsArchivedFalse())
                .thenReturn(Collections.emptyList());

        List<TemplateResponse> result = templateService.getTemplates("engineer1");

        assertEquals(1, result.size());
        TemplateResponse r = result.get(0);
        assertEquals(10L, r.getId());
        assertEquals("Standard Template", r.getName());
        assertEquals("A standard feasibility template", r.getDescription());
        assertNotNull(r.getStructure());
        assertFalse(r.getShared());
        assertFalse(r.getArchived());
    }
}
