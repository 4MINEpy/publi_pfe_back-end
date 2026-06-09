package com.tunisys.pfe2026.dto;

import java.time.Instant;

import com.tunisys.pfe2026.entity.StudyMemberRole;

public record StudyMemberResponse(
    Long id,
    Long userId,
    String username,
    StudyMemberRole role,
    Instant addedAt
) {}