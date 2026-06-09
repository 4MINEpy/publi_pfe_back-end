package com.tunisys.pfe2026.dto;

import java.util.List;

import com.drew.lang.annotations.NotNull;
import com.tunisys.pfe2026.entity.StudyMemberRole;

import jakarta.validation.constraints.NotEmpty;

public record AddStudyMembersRequest(
    @NotEmpty List<StudyMemberEntry> members
) {
    public record StudyMemberEntry(
        @NotNull Long userId,
        @NotNull StudyMemberRole role
    ) {}
}
