package com.tunisys.pfe2026.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SaveDocumentWithChunksDTO {
    private String title;
    private String category;
    private String filePath;
    private String fileType;
    private String rawText;
    private List<String> chunks;  // User-ordered/edited chunks
}
