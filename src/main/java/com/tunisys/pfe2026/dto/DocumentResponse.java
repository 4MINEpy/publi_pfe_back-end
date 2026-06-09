package com.tunisys.pfe2026.dto;

import com.tunisys.pfe2026.entity.DocumentCategory;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentResponse {
    private Long id;
    private String title;
    private String fileType;
    private String filePath;
    private DocumentCategory category;
    private String uploadedAt;
    private int chunkCount;
    private Boolean isArchived; // ← add this

    private boolean hasRawText;
}
