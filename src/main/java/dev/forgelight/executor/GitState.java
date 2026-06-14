package dev.forgelight.executor;

/**
 * The workspace's resulting git state after a run — part of {@link RunResult}
 * (ADR-0024). The workspace dir carries all stateful coupling, so the executor
 * reports what changed there rather than leaking it through other channels.
 *
 * @param headCommit the HEAD commit sha after the run (may be blank if unborn)
 * @param branch     the checked-out branch (the slice branch, typically)
 * @param dirty      whether the working tree has uncommitted changes
 */
public record GitState(String headCommit, String branch, boolean dirty) {

    public static GitState unknown() {
        return new GitState("", "", false);
    }
}
