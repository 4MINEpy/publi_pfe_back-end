package com.tunisys.pfe2026.dto;

import lombok.Data;

@Data
public class DiagramImageRequestDTO {
    private String base64Image; // base64 encoded PNG, no data URI prefix
}
