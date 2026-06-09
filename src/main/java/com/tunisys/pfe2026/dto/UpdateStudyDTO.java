package com.tunisys.pfe2026.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateStudyDTO {
    private String title;
    private String objectives;
    private String technologies;
    private String constraints;
    private String stakeholders;
}
