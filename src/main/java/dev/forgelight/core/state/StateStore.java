package dev.forgelight.core.state;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The single-file SQLite <strong>execution-state</strong> store under
 * {@code .forgelight/}, accessed via plain JDBC against {@code org.xerial:sqlite-jdbc}
 * (no JPA/Hibernate). It records execution state <em>only</em> — stories, runs, gates,
 * workspaces, worktrees, and phase transitions — never the plan, which Jira owns
 * (CLAUDE.md core invariant).
 *
 * <p>{@link #openOrCreate(Path)} opens (or creates) the database file and applies all
 * pending {@link Migrations} via {@link SchemaMigrator}; applying already-applied
 * migrations is a no-op (idempotent). The store holds one JDBC {@link Connection} for
 * its lifetime and is {@link AutoCloseable}.
 *
 * <p>This slice (M0 #03) provides the core entity tables and a create/read API over
 * them. The append-only event log (#04) and the gate atomic-decision transition (#09)
 * are layered on in later slices.
 */
public final class StateStore implements AutoCloseable {

    private final Connection conn;

    private StateStore(Connection conn) {
        this.conn = conn;
    }

    /**
     * Opens or creates the single-file SQLite store at {@code dbFile}, applying all
     * pending schema migrations. Idempotent across opens: an already-migrated file is
     * left unchanged.
     *
     * @param dbFile the SQLite database file (e.g. {@code .forgelight/forgelight.db})
     * @return an open store
     */
    public static StateStore openOrCreate(Path dbFile) {
        try {
            Connection conn = DriverManager.getConnection("jdbc:sqlite:" + dbFile.toAbsolutePath());
            try (Statement st = conn.createStatement()) {
                st.execute("PRAGMA foreign_keys = ON");
            }
            SchemaMigrator.migrate(conn);
            return new StateStore(conn);
        } catch (SQLException e) {
            throw new StateStoreException("failed to open or migrate store at " + dbFile, e);
        }
    }

    // ---- stories ---------------------------------------------------------

    /** Inserts a new story in the given phase and returns the stored record. */
    public Story createStory(String key, String phase) {
        Instant now = Instant.now();
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO stories (key, phase, created_at, updated_at) VALUES (?, ?, ?, ?)")) {
            ps.setString(1, key);
            ps.setString(2, phase);
            ps.setString(3, now.toString());
            ps.setString(4, now.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new StateStoreException("failed to create story " + key, e);
        }
        return new Story(key, phase, now, now);
    }

    /** Reads a story by its key, if present. */
    public Optional<Story> findStory(String key) {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT key, phase, created_at, updated_at FROM stories WHERE key = ?")) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new Story(
                        rs.getString("key"),
                        rs.getString("phase"),
                        Instant.parse(rs.getString("created_at")),
                        Instant.parse(rs.getString("updated_at"))));
            }
        } catch (SQLException e) {
            throw new StateStoreException("failed to read story " + key, e);
        }
    }

    /** Lists all stories, oldest first. */
    public List<Story> listStories() {
        var stories = new ArrayList<Story>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT key, phase, created_at, updated_at FROM stories ORDER BY created_at, key")) {
            while (rs.next()) {
                stories.add(new Story(
                        rs.getString("key"),
                        rs.getString("phase"),
                        Instant.parse(rs.getString("created_at")),
                        Instant.parse(rs.getString("updated_at"))));
            }
        } catch (SQLException e) {
            throw new StateStoreException("failed to list stories", e);
        }
        return stories;
    }

    // ---- runs ------------------------------------------------------------

    /** Inserts a new run (including its fully-resolved prompt artifact) and returns it with its assigned id. */
    public Run createRun(
            String storyKey,
            String sliceKey,
            String model,
            String status,
            String promptArtifact,
            Double costUsd,
            String checkpointSha) {
        Instant now = Instant.now();
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO runs (story_key, slice_key, model, status, prompt_artifact, cost_usd, "
                        + "checkpoint_sha, started_at, stopped_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, storyKey);
            ps.setString(2, sliceKey);
            ps.setString(3, model);
            ps.setString(4, status);
            ps.setString(5, promptArtifact);
            setNullableDouble(ps, 6, costUsd);
            ps.setString(7, checkpointSha);
            ps.setString(8, now.toString());
            ps.setString(9, null);
            ps.executeUpdate();
            long id = generatedId(ps);
            return new Run(id, storyKey, sliceKey, model, status, promptArtifact, costUsd, checkpointSha, now, null);
        } catch (SQLException e) {
            throw new StateStoreException("failed to create run for story " + storyKey, e);
        }
    }

    /** Reads a run by its id, if present. */
    public Optional<Run> findRun(long id) {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, story_key, slice_key, model, status, prompt_artifact, cost_usd, "
                        + "checkpoint_sha, started_at, stopped_at FROM runs WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapRun(rs));
            }
        } catch (SQLException e) {
            throw new StateStoreException("failed to read run " + id, e);
        }
    }

    /** Lists a story's runs, oldest first. */
    public List<Run> listRuns(String storyKey) {
        var runs = new ArrayList<Run>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, story_key, slice_key, model, status, prompt_artifact, cost_usd, "
                        + "checkpoint_sha, started_at, stopped_at FROM runs WHERE story_key = ? ORDER BY id")) {
            ps.setString(1, storyKey);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    runs.add(mapRun(rs));
                }
            }
        } catch (SQLException e) {
            throw new StateStoreException("failed to list runs for story " + storyKey, e);
        }
        return runs;
    }

    private static Run mapRun(ResultSet rs) throws SQLException {
        return new Run(
                rs.getLong("id"),
                rs.getString("story_key"),
                rs.getString("slice_key"),
                rs.getString("model"),
                rs.getString("status"),
                rs.getString("prompt_artifact"),
                nullableDouble(rs, "cost_usd"),
                rs.getString("checkpoint_sha"),
                Instant.parse(rs.getString("started_at")),
                parseNullableInstant(rs.getString("stopped_at")));
    }

    // ---- gates -----------------------------------------------------------

    /** Inserts a new gate in the given kind/state and returns it with its assigned id. */
    public Gate createGate(String storyKey, String sliceKey, String kind, String state) {
        Instant now = Instant.now();
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO gates (story_key, slice_key, kind, state, created_at) VALUES (?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, storyKey);
            ps.setString(2, sliceKey);
            ps.setString(3, kind);
            ps.setString(4, state);
            ps.setString(5, now.toString());
            ps.executeUpdate();
            long id = generatedId(ps);
            return new Gate(id, storyKey, sliceKey, kind, state, now);
        } catch (SQLException e) {
            throw new StateStoreException("failed to create gate for story " + storyKey, e);
        }
    }

    /** Reads a gate by its id, if present. */
    public Optional<Gate> findGate(long id) {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, story_key, slice_key, kind, state, created_at FROM gates WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new Gate(
                        rs.getLong("id"),
                        rs.getString("story_key"),
                        rs.getString("slice_key"),
                        rs.getString("kind"),
                        rs.getString("state"),
                        Instant.parse(rs.getString("created_at"))));
            }
        } catch (SQLException e) {
            throw new StateStoreException("failed to read gate " + id, e);
        }
    }

    // ---- workspaces & worktrees -----------------------------------------

    /** Inserts a new workspace and returns it with its assigned id. */
    public Workspace createWorkspace(String storyKey, String sliceKey, String parentDir) {
        Instant now = Instant.now();
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO workspaces (story_key, slice_key, parent_dir, created_at) VALUES (?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, storyKey);
            ps.setString(2, sliceKey);
            ps.setString(3, parentDir);
            ps.setString(4, now.toString());
            ps.executeUpdate();
            long id = generatedId(ps);
            return new Workspace(id, storyKey, sliceKey, parentDir, now);
        } catch (SQLException e) {
            throw new StateStoreException("failed to create workspace for story " + storyKey, e);
        }
    }

    /** Reads a workspace by its id, if present. */
    public Optional<Workspace> findWorkspace(long id) {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, story_key, slice_key, parent_dir, created_at FROM workspaces WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new Workspace(
                        rs.getLong("id"),
                        rs.getString("story_key"),
                        rs.getString("slice_key"),
                        rs.getString("parent_dir"),
                        Instant.parse(rs.getString("created_at"))));
            }
        } catch (SQLException e) {
            throw new StateStoreException("failed to read workspace " + id, e);
        }
    }

    /** Inserts a new worktree under a workspace and returns it with its assigned id. */
    public Worktree createWorktree(long workspaceId, String repoName, String path, String branch) {
        Instant now = Instant.now();
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO worktrees (workspace_id, repo_name, path, branch, created_at) VALUES (?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, workspaceId);
            ps.setString(2, repoName);
            ps.setString(3, path);
            ps.setString(4, branch);
            ps.setString(5, now.toString());
            ps.executeUpdate();
            long id = generatedId(ps);
            return new Worktree(id, workspaceId, repoName, path, branch, now);
        } catch (SQLException e) {
            throw new StateStoreException("failed to create worktree in workspace " + workspaceId, e);
        }
    }

    /** Lists the worktrees of a workspace, oldest first. */
    public List<Worktree> listWorktrees(long workspaceId) {
        var worktrees = new ArrayList<Worktree>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, workspace_id, repo_name, path, branch, created_at FROM worktrees "
                        + "WHERE workspace_id = ? ORDER BY id")) {
            ps.setLong(1, workspaceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    worktrees.add(new Worktree(
                            rs.getLong("id"),
                            rs.getLong("workspace_id"),
                            rs.getString("repo_name"),
                            rs.getString("path"),
                            rs.getString("branch"),
                            Instant.parse(rs.getString("created_at"))));
                }
            }
        } catch (SQLException e) {
            throw new StateStoreException("failed to list worktrees for workspace " + workspaceId, e);
        }
        return worktrees;
    }

    // ---- phase transitions ----------------------------------------------

    /** Records a story's phase transition and returns it with its assigned id. */
    public PhaseTransition recordPhaseTransition(String storyKey, String fromPhase, String toPhase) {
        Instant now = Instant.now();
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO phase_transitions (story_key, from_phase, to_phase, at) VALUES (?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, storyKey);
            ps.setString(2, fromPhase);
            ps.setString(3, toPhase);
            ps.setString(4, now.toString());
            ps.executeUpdate();
            long id = generatedId(ps);
            return new PhaseTransition(id, storyKey, fromPhase, toPhase, now);
        } catch (SQLException e) {
            throw new StateStoreException("failed to record phase transition for story " + storyKey, e);
        }
    }

    /** Lists a story's phase transitions in order. */
    public List<PhaseTransition> listPhaseTransitions(String storyKey) {
        var transitions = new ArrayList<PhaseTransition>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, story_key, from_phase, to_phase, at FROM phase_transitions "
                        + "WHERE story_key = ? ORDER BY id")) {
            ps.setString(1, storyKey);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    transitions.add(new PhaseTransition(
                            rs.getLong("id"),
                            rs.getString("story_key"),
                            rs.getString("from_phase"),
                            rs.getString("to_phase"),
                            Instant.parse(rs.getString("at"))));
                }
            }
        } catch (SQLException e) {
            throw new StateStoreException("failed to list phase transitions for story " + storyKey, e);
        }
        return transitions;
    }

    // ---- helpers ---------------------------------------------------------

    private static long generatedId(PreparedStatement ps) throws SQLException {
        try (ResultSet keys = ps.getGeneratedKeys()) {
            if (!keys.next()) {
                throw new SQLException("no generated key returned");
            }
            return keys.getLong(1);
        }
    }

    private static void setNullableDouble(PreparedStatement ps, int index, Double value) throws SQLException {
        if (value == null) {
            ps.setNull(index, java.sql.Types.REAL);
        } else {
            ps.setDouble(index, value);
        }
    }

    private static Double nullableDouble(ResultSet rs, String column) throws SQLException {
        double value = rs.getDouble(column);
        return rs.wasNull() ? null : value;
    }

    private static Instant parseNullableInstant(String value) {
        return value == null ? null : Instant.parse(value);
    }

    @Override
    public void close() {
        try {
            conn.close();
        } catch (SQLException e) {
            throw new StateStoreException("failed to close store", e);
        }
    }
}
