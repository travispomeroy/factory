package dev.forgelight.registry;

import java.util.Optional;

/**
 * One repository in the {@link Registry}: the factory may create story/slice
 * branches and worktrees in it. Immutable.
 *
 * @param name             the logical name (the YAML map key for this repo)
 * @param remote           the git remote URL (required)
 * @param role             the {@link RepoRole} this repo plays (required)
 * @param check            the check command run after a run in this repo (required)
 * @param teamConventions  optional reference to a per-repo {@code team-conventions.yaml};
 *                         parsed but not consumed in M0
 */
public record RepoEntry(
        String name,
        String remote,
        RepoRole role,
        String check,
        String teamConventions
) {
    /** The optional {@code team-conventions.yaml} reference, if declared. */
    public Optional<String> teamConventionsRef() {
        return Optional.ofNullable(teamConventions);
    }
}
