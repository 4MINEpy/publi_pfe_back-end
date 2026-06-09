package com.tunisys.pfe2026.event;

import java.time.Instant;

/**
 * Fired when an admin changes or archives a template owned by a different user.
 * Used to notify the original engineer that "their" template was touched.
 */
public record TemplateModifiedByAdminEvent(
        Long templateId,
        String templateName,
        String ownerUsername,
        String adminUsername,
        Action action,
        Instant occurredAt
) {
    public enum Action { UPDATED, ARCHIVED }
}
