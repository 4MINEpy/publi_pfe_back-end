package com.tunisys.pfe2026.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import com.tunisys.pfe2026.dto.SectionEditingEventType;
import com.tunisys.pfe2026.dto.SectionEditingMessage;
import com.tunisys.pfe2026.entity.Section;
import com.tunisys.pfe2026.entity.Study;
import com.tunisys.pfe2026.entity.StudyMember;
import com.tunisys.pfe2026.entity.StudyMemberRole;
import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.exception.AccessDeniedException;
import com.tunisys.pfe2026.exception.SectionLockedException;
import com.tunisys.pfe2026.repository.SectionRepository;
import com.tunisys.pfe2026.repository.StudyMemberRepository;
import com.tunisys.pfe2026.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class SectionLockServiceTest {

    @Mock
    private SectionRepository sectionRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private StudyMemberRepository studyMemberRepository;

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private SectionLockService sectionLockService;

    private User engineer;
    private User otherUser;
    private Section section;

    @BeforeEach
    void setUp() {
        engineer = User.builder().id(1L).username("engineer1").build();
        otherUser = User.builder().id(2L).username("engineer2").build();

        Study study = Study.builder().id(10L).build();
        section = Section.builder()
                .id(50L)
                .title("Architecture")
                .content("Old")
                .study(study)
                .build();

        StudyMember engineerMembership = StudyMember.builder()
                .study(study)
                .user(engineer)
                .role(StudyMemberRole.ENGINEER)
                .build();

        when(userRepository.findByUsername("engineer1")).thenReturn(engineer);
        when(studyMemberRepository.findFirstByStudyIdAndUserId(10L, 1L)).thenReturn(Optional.of(engineerMembership));
    }

    @Test
    void lockSection_shouldLockAndBroadcastWhenAvailable() {
        when(sectionRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(section));

        SectionEditingMessage result = sectionLockService.lockSection(50L, "engineer1");

        assertEquals(SectionEditingEventType.SECTION_LOCKED, result.eventType());
        assertEquals("engineer1", result.lockedByUsername());
        assertNotNull(section.getLockedAt());
        assertEquals(engineer, section.getLockedBy());
        verify(sectionRepository).save(section);
        verify(messagingTemplate).convertAndSend(eq("/topic/section/50"), any(SectionEditingMessage.class));
    }

    @Test
    void lockSection_shouldThrowWhenLockedByAnotherUser() {
        section.setLockedBy(otherUser);
        section.setLockedAt(Instant.now());
        when(sectionRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(section));

        assertThrows(SectionLockedException.class, () -> sectionLockService.lockSection(50L, "engineer1"));

        verify(sectionRepository, never()).save(any(Section.class));
    }

    @Test
    void broadcastContentUpdate_shouldRejectWhenCallerDoesNotHoldLock() {
        section.setLockedBy(otherUser);
        section.setLockedAt(Instant.now());
        when(sectionRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(section));

        assertThrows(AccessDeniedException.class,
                () -> sectionLockService.broadcastContentUpdate(50L, "new content", "engineer1"));

        verify(messagingTemplate, never()).convertAndSend(eq("/topic/section/50"), any(SectionEditingMessage.class));
    }

    @Test
    void unlockSection_shouldPersistFinalContentAndClearLock() {
        section.setLockedBy(engineer);
        section.setLockedAt(Instant.now());
        when(sectionRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(section));

        SectionEditingMessage result = sectionLockService.unlockSection(50L, "final content", "engineer1");

        assertEquals(SectionEditingEventType.SECTION_UNLOCKED, result.eventType());
        assertEquals("final content", section.getContent());
        assertNull(section.getLockedBy());
        assertNull(section.getLockedAt());
        verify(sectionRepository).save(section);
        verify(messagingTemplate).convertAndSend(eq("/topic/section/50"), any(SectionEditingMessage.class));
    }
}