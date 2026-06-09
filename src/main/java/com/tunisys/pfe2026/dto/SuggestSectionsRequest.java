package com.tunisys.pfe2026.dto;

import java.util.List;
import lombok.Data;

@Data
public class SuggestSectionsRequest {
    private String name;
    private String description;
    private List<String> existingSectionTitles;
}
