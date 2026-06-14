package dev.forgelight.core.state;

import java.util.List;

/**
 * One ordered, versioned schema migration step: a monotonically increasing
 * {@link #version()}, a human-readable {@link #description()}, and the DDL/DML
 * {@link #statements()} that bring the schema to that version.
 *
 * <p>Migrations are applied in version order, each in a transaction, and the
 * applied version is recorded in the {@code schema_version} table so that
 * re-applying an already-applied migration is a no-op (idempotent open-or-create).
 *
 * @param version     the version this migration brings the schema to (1, 2, …)
 * @param description what the migration does (recorded for audit)
 * @param statements  the SQL statements, executed in order within one transaction
 */
public record Migration(int version, String description, List<String> statements) {

    public Migration {
        if (version < 1) {
            throw new IllegalArgumentException("migration version must be >= 1, was " + version);
        }
        statements = List.copyOf(statements);
    }
}
