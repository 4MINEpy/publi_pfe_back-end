package com.tunisys.pfe2026.dto;

import com.tunisys.pfe2026.entity.DocumentCategory;

import lombok.Data;

@Data
public class CreateDocumentTextDTO {
    private String title;
    private String text;
    private DocumentCategory category;
}
