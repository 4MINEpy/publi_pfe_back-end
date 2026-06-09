package com.tunisys.pfe2026.entity;

/**
 * Lifecycle status of a Study.
 *
 *   DRAFT     — engineer can edit freely.
 *   IN_REVIEW — submitted; waiting for a manager decision; engineer can still edit (the frozen
 *               snapshot under review is immutable).
 *   COMPLETED — a manager approved the latest submitted version. Locked: read-only for everyone,
 *               no further edits, no resubmission, no new versions.
 *   REJECTED  — kept for backwards compatibility with rows persisted before the
 *               version-level review status existed. New rejections set the study back to DRAFT
 *               and mark the rejected version itself via VersionReviewStatus.
 *   APPROVED  — kept for backwards compatibility with rows persisted before COMPLETED was added.
 *               Treated equivalently to COMPLETED at runtime.
 */
public enum StudyStatus {
    DRAFT,
    IN_REVIEW,
    APPROVED,
    REJECTED,
    COMPLETED
}
