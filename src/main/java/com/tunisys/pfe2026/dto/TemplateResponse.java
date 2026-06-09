package com.tunisys.pfe2026.dto;

import lombok.*;

import java.time.Instant;
import java.util.Map;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class TemplateResponse {
    private Long id;
    private String name;
    private String description;
    private Map<String, Object> structure;
    private Boolean shared;        // was: boolean isShared
    private Instant createdAt;
    private Instant updatedAt;
    private Boolean archived;      // was: boolean isArchived
    private Boolean official;      // new: indicates if it's an official template
    private String createdBy;      // new: tracks owner
}