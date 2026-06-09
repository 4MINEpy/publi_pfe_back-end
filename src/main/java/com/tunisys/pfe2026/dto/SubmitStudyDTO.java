package com.tunisys.pfe2026.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubmitStudyDTO {
    
    public enum VersionType {
        MAJOR,
        MINOR
    }
    
    private VersionType versionType;
    private String changesSummary;
}
