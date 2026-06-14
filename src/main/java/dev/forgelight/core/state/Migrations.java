package dev.forgelight.core.state;

import java.util.List;

/**
 * The ordered, append-only list of schema {@link Migration}s for the execution-state
 * store. New schema changes are added as a <em>new</em> migration with the next
 * version number; existing migrations are never edited (editing an applied migration
 * would desync deployed databases). This list is the single source of truth for the
 * store's schema shape.
 *
 * <p>This slice (M0 #03) defines the core entity tables — stories, runs (with a
 * prompt-artifact column), gates, workspaces, worktrees, and phase_transitions —
 * recording <em>execution state only</em>. The append-only event log (#04) and the
 * gate atomic-decision columns (#09) arrive as later migrations in this same list.
 */
final class Migrations {

    private Migrations() {
    }

    /** All migrations in version order. */
    static List<Migration> all() {
        return List.of(coreEntityTables());
    }

    /**
     * V1 — core execution-state entity tables. Every timestamp is stored as an
     * ISO-8601 UTC string ({@code TEXT}) for portability and inspectability;
     * monetary cost is {@code REAL}. Foreign keys keep worktrees tied to their
     * workspace.
     */
    private static Migration coreEntityTables() {
        return new Migration(1, "core execution-state entity tables", List.of(
                """
                CREATE TABLE stories (
                    key        TEXT PRIMARY KEY,
                    phase      TEXT NOT NULL,
                    created_at TEXT NOT NULL,
                    updated_at TEXT NOT NULL
                )
                """,
                """
                CREATE TABLE runs (
                    id              INTEGER PRIMARY KEY AUTOINCREMENT,
                    story_key       TEXT NOT NULL,
                    slice_key       TEXT,
                    model           TEXT,
                    status          TEXT NOT NULL,
                    prompt_artifact TEXT,
                    cost_usd        REAL,
                    checkpoint_sha  TEXT,
                    started_at      TEXT NOT NULL,
                    stopped_at      TEXT,
                    FOREIGN KEY (story_key) REFERENCES stories (key)
                )
                """,
                """
                CREATE TABLE gates (
                    id         INTEGER PRIMARY KEY AUTOINCREMENT,
                    story_key  TEXT NOT NULL,
                    slice_key  TEXT,
                    kind       TEXT NOT NULL,
                    state      TEXT NOT NULL,
                    created_at TEXT NOT NULL,
                    FOREIGN KEY (story_key) REFERENCES stories (key)
                )
                """,
                """
                CREATE TABLE workspaces (
                    id         INTEGER PRIMARY KEY AUTOINCREMENT,
                    story_key  TEXT NOT NULL,
                    slice_key  TEXT NOT NULL,
                    parent_dir TEXT NOT NULL,
                    created_at TEXT NOT NULL,
                    FOREIGN KEY (story_key) REFERENCES stories (key)
                )
                """,
                """
                CREATE TABLE worktrees (
                    id           INTEGER PRIMARY KEY AUTOINCREMENT,
                    workspace_id INTEGER NOT NULL,
                    repo_name    TEXT NOT NULL,
                    path         TEXT NOT NULL,
                    branch       TEXT NOT NULL,
                    created_at   TEXT NOT NULL,
                    FOREIGN KEY (workspace_id) REFERENCES workspaces (id)
                )
                """,
                """
                CREATE TABLE phase_transitions (
                    id         INTEGER PRIMARY KEY AUTOINCREMENT,
                    story_key  TEXT NOT NULL,
                    from_phase TEXT,
                    to_phase   TEXT NOT NULL,
                    at         TEXT NOT NULL,
                    FOREIGN KEY (story_key) REFERENCES stories (key)
                )
                """));
    }
}
