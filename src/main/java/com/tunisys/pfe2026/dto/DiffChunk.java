package com.tunisys.pfe2026.dto;

import java.util.List;

public record DiffChunk(
    String type,              // "EQUAL", "INSERT", "DELETE"
    String text,
    int lineNumber,
    List<WordDiff> wordDiffs  // only populated for INSERT/DELETE lines, empty for EQUAL
) {}
