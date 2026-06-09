package com.tunisys.pfe2026.entity;

/**
 * Review status of a frozen study version. The draft version always carries PENDING (and is not
 * meaningful for it — only frozen versions are reviewed).
 *
 *   PENDING  — submitted, waiting for the manager to decide.
 *   APPROVED — accepted by a manager; locks the parent study as COMPLETED.
 *   REJECTED — turned down with a reason. Engineers can read the reason but cannot revert to this
 *              version. The parent study returns to DRAFT so the engineer can resubmit a new version.
 */
public enum VersionReviewStatus {
    PENDING,
    APPROVED,
    REJECTED
}
