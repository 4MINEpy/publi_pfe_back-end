package com.tunisys.pfe2026.dto;

import java.util.List;

import com.tunisys.pfe2026.entity.StudyStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StudyResponse {
    private Long id;
    private String title;
    private String objectives;
    private String technologies;
    private String constraints;
    private String conclusion;
    private StudyStatus status;
    private String createdByUserId;
    private String createdAt;
    private String updatedAt;
    private List<SectionResponse> sections;
    private List<TemplateResponse> templates;
    private List<StudyMemberResponse> members;
    private StudyVersionResponse currentVersion;
}
