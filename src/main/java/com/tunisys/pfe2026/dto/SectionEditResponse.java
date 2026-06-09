package com.tunisys.pfe2026.dto;

import java.util.List;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class SectionEditResponse {
    private Long id;
    private Long sectionId;
    private String sectionTitle;
    private Long versionId;
    private String versionNumber;  // e.g. "1.2"
    private Long editedById;
    private String editedByUsername;
    private List<DiffChunk> diff;
    private String editedAt;
}
