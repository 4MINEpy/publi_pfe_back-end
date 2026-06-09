package com.tunisys.pfe2026.event;

import java.time.Instant;

public record StudySubmittedEvent(
        Long studyId,
        String studyTitle,
        String submittedByUsername,
        Instant submittedAt
) {
}
