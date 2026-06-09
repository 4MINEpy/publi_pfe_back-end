package com.tunisys.pfe2026.dto;

import com.tunisys.pfe2026.entity.VersionReviewStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StudyVersionResponse {

    private Long id;
    private Integer majorVersion;
    private Integer minorVersion;
    private String versionLabel; // e.g., "1.0", "2.3"
    private String changesSummary;
    private String createdAt;
    private String createdBy;
    private boolean isDraft;
    private VersionReviewStatus reviewStatus;
    private String reviewReason;
    private String reviewedAt;
    private String reviewedBy;
}
