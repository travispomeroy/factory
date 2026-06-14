package dev.forgelight.core.state;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Asserts the versioned migration mechanism against a real temp SQLite file:
 * migrations are recorded in a version-tracking table, the core entity tables are
 * created, and re-applying migrations is a no-op (issue 03 idempotency criterion).
 */
class MigrationsTest {

    @TempDir
    Path tempDir;

    private String jdbcUrl() {
        return "jdbc:sqlite:" + tempDir.resolve("forgelight.db").toAbsolutePath();
    }

    @Test
    void migratingTwiceIsANoOp() throws SQLException {
        try (Connection conn = DriverManager.getConnection(jdbcUrl())) {
            List<Integer> firstPass = SchemaMigrator.migrate(conn);
            List<Integer> secondPass = SchemaMigrator.migrate(conn);

            // First open applies all defined migrations; a second open applies nothing.
            assertThat(firstPass).isNotEmpty().containsExactly(1);
            assertThat(secondPass).isEmpty();

            // The schema_version table records each version exactly once (no duplicates).
            assertThat(appliedVersions(conn)).containsExactly(1);
        }
    }

    @Test
    void reopeningANewConnectionDoesNotReapply() throws SQLException {
        String url = jdbcUrl();
        try (Connection conn = DriverManager.getConnection(url)) {
            assertThat(SchemaMigrator.migrate(conn)).containsExactly(1);
        }
        // A brand-new connection to the same file sees the recorded versions and skips them.
        try (Connection conn = DriverManager.getConnection(url)) {
            assertThat(SchemaMigrator.migrate(conn)).isEmpty();
            assertThat(appliedVersions(conn)).containsExactly(1);
        }
    }

    @Test
    void allCoreEntityTablesExistAfterMigration() throws SQLException {
        try (Connection conn = DriverManager.getConnection(jdbcUrl())) {
            SchemaMigrator.migrate(conn);

            assertThat(tableNames(conn)).contains(
                    "stories", "runs", "gates", "workspaces", "worktrees", "phase_transitions");
        }
    }

    @Test
    void runsTableHasAPromptArtifactColumn() throws SQLException {
        try (Connection conn = DriverManager.getConnection(jdbcUrl())) {
            SchemaMigrator.migrate(conn);

            assertThat(columnNames(conn, "runs")).contains("prompt_artifact");
        }
    }

    private static List<Integer> appliedVersions(Connection conn) throws SQLException {
        var versions = new ArrayList<Integer>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT version FROM schema_version ORDER BY version")) {
            while (rs.next()) {
                versions.add(rs.getInt("version"));
            }
        }
        return versions;
    }

    private static List<String> tableNames(Connection conn) throws SQLException {
        var names = new ArrayList<String>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT name FROM sqlite_master WHERE type = 'table'")) {
            while (rs.next()) {
                names.add(rs.getString("name"));
            }
        }
        return names;
    }

    private static List<String> columnNames(Connection conn, String table) throws SQLException {
        var names = new ArrayList<String>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                names.add(rs.getString("name"));
            }
        }
        return names;
    }
}
