package com.tunisys.pfe2026.event;

import java.time.Instant;

import com.tunisys.pfe2026.entity.StudyStatus;

public record StudyReviewDecisionEvent(
        Long studyId,
        String studyTitle,
        String managerUsername,
        StudyStatus decision,
        String reason,
        Instant decidedAt
) {
}