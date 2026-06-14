package dev.forgelight.adapters.tracker;

import java.util.List;

/**
 * Request to create a slice (subtask) under a story via {@link Tracker}. Mirrors
 * the structured fields that keep the dependency graph rehydratable.
 *
 * @param summary   the subtask summary
 * @param execution AFK or HITL
 * @param blockedBy slice keys this slice is blocked by
 * @param repos     the repos this slice touches
 */
public record NewSlice(
        String summary,
        Slice.Execution execution,
        List<String> blockedBy,
        List<String> repos) {

    public NewSlice {
        blockedBy = blockedBy == null ? List.of() : List.copyOf(blockedBy);
        repos = repos == null ? List.of() : List.copyOf(repos);
    }
}
