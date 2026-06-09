package com.tunisys.pfe2026.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import com.tunisys.pfe2026.entity.Notification;
import com.tunisys.pfe2026.entity.Study;
import com.tunisys.pfe2026.entity.StudyMember;
import com.tunisys.pfe2026.entity.StudyMemberRole;
import com.tunisys.pfe2026.entity.StudyStatus;
import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.entity.UserRole;
import com.tunisys.pfe2026.event.StudySubmittedEvent;
import com.tunisys.pfe2026.listener.NotificationEventListener;
import com.tunisys.pfe2026.repository.NotificationRepository;
import com.tunisys.pfe2026.repository.StudyMemberRepository;
import com.tunisys.pfe2026.repository.StudyRepository;

@ExtendWith(MockitoExtension.class)
class NotificationEventListenerTest {

    @Mock
    private StudyRepository studyRepository;

    @Mock
    private StudyMemberRepository studyMemberRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private NotificationEventListener listener;

    private Study study;
    private User managerUser;
    private User engineerUser;

    @BeforeEach
    void setUp() {
        study = Study.builder()
                .id(10L)
                .title("Payments Study")
                .status(StudyStatus.IN_REVIEW)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .isArchived(false)
                .sections(new ArrayList<>())
                .studyTemplates(new ArrayList<>())
                .build();

        managerUser = User.builder()
                .id(1L)
                .username("manager1")
                .roles(Set.of(UserRole.MANAGER))
                .build();

        engineerUser = User.builder()
                .id(2L)
                .username("engineer1")
                .roles(Set.of(UserRole.ENGINEER))
                .build();
    }

    @Test
    void shouldPersistAndPushOnlyToManagerMembers() {
        StudyMember managerMember = StudyMember.builder()
                .study(study)
                .user(managerUser)
                .role(StudyMemberRole.MANAGER)
                .build();

        StudyMember engineerMember = StudyMember.builder()
                .study(study)
                .user(engineerUser)
                .role(StudyMemberRole.ENGINEER)
                .build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(studyMemberRepository.findByStudyId(10L)).thenReturn(List.of(managerMember, engineerMember));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification notification = invocation.getArgument(0);
            notification.setId(100L);
            return notification;
        });

        listener.onStudySubmitted(new StudySubmittedEvent(10L, "Payments Study", "engineer1", Instant.now()));

        verify(notificationRepository, times(1)).save(any(Notification.class));
        verify(messagingTemplate, times(1)).convertAndSendToUser(eq("manager1"), eq("/queue/notifications"), any());
        verify(messagingTemplate, never()).convertAndSendToUser(eq("engineer1"), eq("/queue/notifications"), any());
    }

    @Test
    void shouldCreateNotificationsAgainOnRepeatedSubmitEvents() {
        StudyMember managerMember = StudyMember.builder()
                .study(study)
                .user(managerUser)
                .role(StudyMemberRole.MANAGER)
                .build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(studyMemberRepository.findByStudyId(10L)).thenReturn(List.of(managerMember));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification notification = invocation.getArgument(0);
            notification.setId(100L);
            return notification;
        });

        listener.onStudySubmitted(new StudySubmittedEvent(10L, "Payments Study", "engineer1", Instant.now()));
        listener.onStudySubmitted(new StudySubmittedEvent(10L, "Payments Study", "engineer1", Instant.now()));

        verify(notificationRepository, times(2)).save(any(Notification.class));
        verify(messagingTemplate, times(2)).convertAndSendToUser(eq("manager1"), eq("/queue/notifications"), any());
    }

    @Test
    void shouldSkipWhenNoManagerRecipients() {
        StudyMember engineerMember = StudyMember.builder()
                .study(study)
                .user(engineerUser)
                .role(StudyMemberRole.ENGINEER)
                .build();

        when(studyRepository.findById(10L)).thenReturn(Optional.of(study));
        when(studyMemberRepository.findByStudyId(10L)).thenReturn(List.of(engineerMember));

        listener.onStudySubmitted(new StudySubmittedEvent(10L, "Payments Study", "engineer1", Instant.now()));

        verify(notificationRepository, never()).save(any(Notification.class));
        verify(messagingTemplate, never()).convertAndSendToUser(any(), any(), any());
    }
}
