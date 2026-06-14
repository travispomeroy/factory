package dev.forgelight.core.state;

import java.time.Instant;

/**
 * A {@code Worktree} is one git worktree inside a {@link Workspace} — one per
 * touched repo, checked out on the slice branch ({@code forgelight/slice/<KEY>}).
 * The worktree manager reconciles these rows against {@code git worktree list} on
 * crash recovery (ADR-0006); the store is the row, git is the truth.
 *
 * @param id          store-assigned worktree identity
 * @param workspaceId the owning workspace's identity
 * @param repoName    the registry repo this worktree checks out
 * @param path        the worktree directory on disk
 * @param branch      the branch the worktree is checked out on
 * @param createdAt   when the worktree was created
 */
public record Worktree(
        long id,
        long workspaceId,
        String repoName,
        String path,
        String branch,
        Instant createdAt) {
}
