package com.tunisys.pfe2026.dto;

public record SectionEditingMessage(
        Long sectionId,
        String lockedByUsername,
        String content,
        SectionEditingEventType eventType
) {
}