package com.tunisys.pfe2026.dto;

/** One runner-up category in a classifier prediction. */
public record CategoryAlternative(
        String category,
        Double confidence
) {}
