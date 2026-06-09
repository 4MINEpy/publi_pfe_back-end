package com.tunisys.pfe2026.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * One-shot schema fix-ups for cases where Hibernate's {@code ddl-auto=update} cannot evolve a
 * pre-existing schema element on its own — most notably check constraints attached to enum
 * columns, which Hibernate generates at CREATE time and never refreshes afterwards.
 *
 * <p>Each statement uses {@code IF EXISTS} (or is otherwise idempotent) so this runner is safe to
 * run on every boot.
 */
@Component
@Order(0)
public class SchemaMigrationRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaMigrationRunner.class);

    private final JdbcTemplate jdbc;

    public SchemaMigrationRunner(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(String... args) {
        // The check constraint on studies.status was generated with the original 4-value enum
        // (DRAFT/IN_REVIEW/APPROVED/REJECTED). When COMPLETED was added, the constraint kept
        // rejecting updates. Drop it — the enum is still enforced at the JPA layer.
        dropConstraintIfExists("studies", "studies_status_check");

        // Same defensive drop for the study_versions.review_status column, in case Hibernate
        // generated a partial check before all enum values were known.
        dropConstraintIfExists("study_versions", "study_versions_review_status_check");

        // notifications.study_id used to be NOT NULL. Template-related notifications have no
        // study context, so relax the constraint. The JPA model now declares the column
        // nullable, but Hibernate's update mode never relaxes NOT NULL on its own.
        dropNotNullIfExists("notifications", "study_id");
    }

    private void dropConstraintIfExists(String table, String constraint) {
        try {
            jdbc.execute("ALTER TABLE " + table + " DROP CONSTRAINT IF EXISTS " + constraint);
            log.info("Schema migration: dropped constraint {} on {} (if it existed)", constraint, table);
        } catch (Exception e) {
            log.warn("Schema migration: could not drop {} on {}: {}", constraint, table, e.getMessage());
        }
    }

    private void dropNotNullIfExists(String table, String column) {
        try {
            jdbc.execute("ALTER TABLE " + table + " ALTER COLUMN " + column + " DROP NOT NULL");
            log.info("Schema migration: relaxed NOT NULL on {}.{} (if it existed)", table, column);
        } catch (Exception e) {
            // PostgreSQL throws if the column is already nullable — harmless.
            log.debug("Schema migration: NOT NULL on {}.{} already absent or could not be dropped: {}",
                    table, column, e.getMessage());
        }
    }
}
