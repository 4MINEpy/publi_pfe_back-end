package com.tunisys.pfe2026.dto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateTemplateDTO {
    private String name;
    private String description;
    private Map<String, Object> structure;
    private Boolean shared;


}
