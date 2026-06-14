package dev.forgelight.adapters.tracker;

import java.util.List;

/**
 * A slice — a tracer-bullet vertical subtask, materialized as a tracker subtask.
 * The structured fields here are what make the dependency graph rehydratable from
 * the tracker (CLAUDE.md invariant): {@code blockedBy} edges, the AFK/HITL
 * {@code execution} tag, and the {@code repos} annotations.
 *
 * @param key       the subtask key (e.g. {@code PAY-1383})
 * @param storyKey  the parent story key
 * @param summary   the subtask summary
 * @param execution AFK or HITL
 * @param blockedBy slice keys this slice is blocked by (the dependency edges)
 * @param repos     the repos this slice touches (the scope annotations)
 */
public record Slice(
        String key,
        String storyKey,
        String summary,
        Execution execution,
        List<String> blockedBy,
        List<String> repos) {

    public Slice {
        blockedBy = blockedBy == null ? List.of() : List.copyOf(blockedBy);
        repos = repos == null ? List.of() : List.copyOf(repos);
    }

    public enum Execution {AFK, HITL}
}
