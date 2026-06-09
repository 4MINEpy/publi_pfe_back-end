package com.tunisys.pfe2026.exception;

public class SectionLockedException extends RuntimeException {

    private final Long sectionId;
    private final String lockedByUsername;

    public SectionLockedException(Long sectionId, String lockedByUsername) {
        super("Section " + sectionId + " is already locked by " + lockedByUsername);
        this.sectionId = sectionId;
        this.lockedByUsername = lockedByUsername;
    }

    public Long getSectionId() {
        return sectionId;
    }

    public String getLockedByUsername() {
        return lockedByUsername;
    }
}