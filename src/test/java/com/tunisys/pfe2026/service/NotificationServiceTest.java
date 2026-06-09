package com.tunisys.pfe2026.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tunisys.pfe2026.dto.NotificationMessageDTO;
import com.tunisys.pfe2026.entity.Notification;
import com.tunisys.pfe2026.entity.Study;
import com.tunisys.pfe2026.entity.User;
import com.tunisys.pfe2026.exception.ResourceNotFoundException;
import com.tunisys.pfe2026.repository.NotificationRepository;
import com.tunisys.pfe2026.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private NotificationService notificationService;

    @Test
    void shouldReturnCurrentUserNotifications() {
        User user = User.builder().id(7L).username("manager1").build();
        Study study = Study.builder().id(50L).build();

        Notification first = Notification.builder()
                .id(2L)
                .message("Second")
                .type("INFO")
                .isRead(false)
                .createdAt(Instant.parse("2026-03-30T10:16:30Z"))
                .study(study)
                .user(user)
                .build();

        Notification second = Notification.builder()
                .id(1L)
                .message("First")
                .type("INFO")
                .isRead(true)
                .createdAt(Instant.parse("2026-03-30T10:15:30Z"))
                .study(study)
                .user(user)
                .build();

        when(userRepository.findByUsername("manager1")).thenReturn(user);
        when(notificationRepository.findByUserIdOrderByCreatedAtDesc(7L)).thenReturn(List.of(first, second));

        List<NotificationMessageDTO> result = notificationService.getMyNotifications("manager1");

        assertEquals(2, result.size());
        assertEquals(2L, result.get(0).id());
        assertEquals("Second", result.get(0).message());
        assertEquals(50L, result.get(0).studyId());
        assertEquals(1L, result.get(1).id());
    }

    @Test
    void shouldThrowWhenUserDoesNotExist() {
        when(userRepository.findByUsername("missing")).thenReturn(null);

        assertThrows(ResourceNotFoundException.class,
                () -> notificationService.getMyNotifications("missing"));

        verify(notificationRepository, never()).findByUserIdOrderByCreatedAtDesc(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void shouldMarkNotificationAsRead() {
        User user = User.builder().id(7L).username("manager1").build();
        Notification notification = Notification.builder()
                .id(101L)
                .isRead(false)
                .user(user)
                .build();

        when(userRepository.findByUsername("manager1")).thenReturn(user);
        when(notificationRepository.findByIdAndUserId(101L, 7L)).thenReturn(Optional.of(notification));

        notificationService.markAsRead(101L, "manager1");

        assertEquals(true, notification.isRead());
        verify(notificationRepository).save(notification);
    }

    @Test
    void shouldNotSaveWhenNotificationAlreadyRead() {
        User user = User.builder().id(7L).username("manager1").build();
        Notification notification = Notification.builder()
                .id(101L)
                .isRead(true)
                .user(user)
                .build();

        when(userRepository.findByUsername("manager1")).thenReturn(user);
        when(notificationRepository.findByIdAndUserId(101L, 7L)).thenReturn(Optional.of(notification));

        notificationService.markAsRead(101L, "manager1");

        verify(notificationRepository, never()).save(notification);
    }

    @Test
    void shouldThrowWhenNotificationDoesNotBelongToUser() {
        User user = User.builder().id(7L).username("manager1").build();
        when(userRepository.findByUsername("manager1")).thenReturn(user);
        when(notificationRepository.findByIdAndUserId(404L, 7L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> notificationService.markAsRead(404L, "manager1"));

        verify(notificationRepository, never()).save(org.mockito.ArgumentMatchers.any(Notification.class));
    }
}