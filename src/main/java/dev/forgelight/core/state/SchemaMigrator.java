package dev.forgelight.core.state;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Applies the versioned, ordered {@link Migrations} to a SQLite database and records
 * which versions have been applied in a {@code schema_version} tracking table.
 *
 * <p>Migration application is <strong>idempotent</strong>: each migration runs only
 * if its version is not already recorded, so opening an already-migrated database
 * applies nothing (a no-op). Each migration's statements and its version-tracking
 * insert run inside a single transaction, so a crash mid-migration leaves the
 * version unrecorded and the migration is retried cleanly on the next open.
 */
final class SchemaMigrator {

    private SchemaMigrator() {
    }

    /** Applies every pending migration in version order. Returns the versions newly applied. */
    static List<Integer> migrate(Connection conn) throws SQLException {
        ensureVersionTable(conn);
        Set<Integer> applied = appliedVersions(conn);

        boolean priorAutoCommit = conn.getAutoCommit();
        conn.setAutoCommit(false);
        var newlyApplied = new java.util.ArrayList<Integer>();
        try {
            for (Migration migration : Migrations.all()) {
                if (applied.contains(migration.version())) {
                    continue; // idempotent: already applied, skip
                }
                applyOne(conn, migration);
                conn.commit();
                newlyApplied.add(migration.version());
            }
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(priorAutoCommit);
        }
        return List.copyOf(newlyApplied);
    }

    private static void ensureVersionTable(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS schema_version (
                        version    INTEGER PRIMARY KEY,
                        description TEXT NOT NULL,
                        applied_at TEXT NOT NULL
                    )
                    """);
        }
    }

    private static Set<Integer> appliedVersions(Connection conn) throws SQLException {
        Set<Integer> versions = new LinkedHashSet<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT version FROM schema_version")) {
            while (rs.next()) {
                versions.add(rs.getInt("version"));
            }
        }
        return versions;
    }

    private static void applyOne(Connection conn, Migration migration) throws SQLException {
        try (Statement st = conn.createStatement()) {
            for (String sql : migration.statements()) {
                st.executeUpdate(sql);
            }
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO schema_version (version, description, applied_at) VALUES (?, ?, ?)")) {
            ps.setInt(1, migration.version());
            ps.setString(2, migration.description());
            ps.setString(3, Instant.now().toString());
            ps.executeUpdate();
        }
    }
}
