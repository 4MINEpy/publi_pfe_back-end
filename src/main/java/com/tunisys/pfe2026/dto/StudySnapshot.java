package com.tunisys.pfe2026.dto;

import java.util.List;

public record StudySnapshot(
    String title,
    String objectives,
    String technologies,
    String constraints,
    String stakeholders,
    List<SectionSnapshot> sections
) {
    public record SectionSnapshot(
        Long id,
        String title,
        String content,
        Integer orderNumber,
        boolean isGeneratedByAI
    ) {}
}
