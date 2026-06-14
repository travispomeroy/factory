package dev.forgelight.core.state;

import java.time.Instant;

/**
 * A {@code Workspace} is the filesystem a slice agent works in: a parent directory
 * holding one git worktree per touched repo, all on the slice branch (ADR-0002).
 * The store records the workspace's identity, the slice it serves, and its parent
 * directory; the per-repo worktrees are recorded as {@link Worktree} rows.
 *
 * @param id        store-assigned workspace identity
 * @param storyKey  the owning story's top-level key
 * @param sliceKey  the slice (Jira subtask) key this workspace serves
 * @param parentDir the workspace parent directory (the agent's CWD, ADR-0024)
 * @param createdAt when the workspace was created
 */
public record Workspace(
        long id,
        String storyKey,
        String sliceKey,
        String parentDir,
        Instant createdAt) {
}
