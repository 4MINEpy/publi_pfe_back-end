package com.tunisys.pfe2026.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateSectionDiagramDTO {
    private String diagramType;
    private String diagramCode;
    private Integer orderNumber;
    private Boolean isGeneratedByAI;
}