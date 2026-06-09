package com.tunisys.pfe2026.dto;

import com.tunisys.pfe2026.entity.DocumentCategory;
import lombok.Data;

@Data
public class UpdateDocumentDTO {
    private String title;
    private DocumentCategory category;
}