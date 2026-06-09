package com.tunisys.pfe2026.event;

import java.time.Instant;

public record ManagerCommentCreatedEvent(
        Long studyId,
        Long versionId,
        Long sectionSnapshotId,
        String studyTitle,
        String managerUsername,
        String commentContent,
        Instant createdAt
) {
}