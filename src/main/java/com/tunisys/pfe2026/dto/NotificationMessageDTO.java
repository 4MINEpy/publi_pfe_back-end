package com.tunisys.pfe2026.dto;

import java.time.Instant;

import com.tunisys.pfe2026.entity.Notification;

public record NotificationMessageDTO(
        Long id,
        String message,
        String type,
        boolean isRead,
        Instant createdAt,
        Long studyId,
        Long templateId
) {
    public static NotificationMessageDTO from(Notification notification) {
        return new NotificationMessageDTO(
                notification.getId(),
                notification.getMessage(),
                notification.getType(),
                notification.isRead(),
                notification.getCreatedAt(),
                notification.getStudy() != null ? notification.getStudy().getId() : null,
                notification.getTemplate() != null ? notification.getTemplate().getId() : null
        );
    }
}
