package com.tunisys.pfe2026.dto;

import java.util.List;

public record UserSummaryResponse(
    Long id,
    String username,
    List<String> roles
) {}
