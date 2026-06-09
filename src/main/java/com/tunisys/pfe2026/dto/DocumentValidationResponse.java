package com.tunisys.pfe2026.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentValidationResponse {
    @JsonProperty("isValid")
    private boolean isValid;
    private String message;
    private String reason;
    private List<ChunkPreview> chunks;
    private String rawText;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChunkPreview {
        private int index;
        private String content;
        private int length;
    }
}
