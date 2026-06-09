package com.tunisys.pfe2026.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CommentResponse {
    private Long id;
    private String content;
    private String createdAt;
    private String username;
    private Long studyId;
    private Long versionId;
    private Long sectionSnapshotId;
    private String sectionSnapshotTitle;
}