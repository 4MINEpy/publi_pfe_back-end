package com.tunisys.pfe2026.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateStudyDTO {
    private String title;
    private String objectives;
    private String technologies;
    private String constraints;
    private String stakeholders;
    private List<CreateSectionDTO> sections;
    private List<Long> templateIds;
}
