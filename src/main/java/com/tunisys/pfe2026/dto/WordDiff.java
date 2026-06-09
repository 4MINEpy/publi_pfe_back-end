package com.tunisys.pfe2026.dto;

public record WordDiff(
    String type,  // "EQUAL", "INSERT", "DELETE"
    String text
) {}
