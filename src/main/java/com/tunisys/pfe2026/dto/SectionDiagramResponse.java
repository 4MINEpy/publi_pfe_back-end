package com.tunisys.pfe2026.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SectionDiagramResponse {
    private Long id;
    private String diagramType;
    private String diagramCode;
    private String diagramImagePath;
    private boolean isGeneratedByAI;
    private Integer orderNumber;
    private String createdAt;
    private String updatedAt;
}