package com.tunisys.pfe2026.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SectionResponse {
    private Long id;
    private String title;
    private String content;
    private Integer orderNumber;
    private String templateName;
    private Long studyId;
    private boolean isGeneratedByAI;
    private String createdAt;
    private String updatedAt;
}
