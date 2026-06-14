package dev.forgelight.adapters.tracker;

import java.util.List;
import java.util.Optional;

/**
 * The {@code Tracker} seam (Jira v1). Jira is the system of record for the plan:
 * the slice dependency graph must be fully rehydratable from subtasks at any time
 * (CLAUDE.md invariant), so {@code blocked-by} edges, AFK/HITL tags, and repo
 * annotations live as structured subtask fields read through this seam — never in
 * {@code .forgelight/}.
 *
 * <p>M0 ships a stub honoring this contract with no network calls; M1 wires the
 * real Jira adapter. No code outside the wiring layer may import the concrete
 * adapter (ArchUnit, ADR-0030).
 */
public interface Tracker {

    /** Fetch a top-level work item (story / bug / defect / spike) by key. */
    Optional<Story> getStory(String storyKey);

    /** The slices (subtasks) of a story, in tracker order. */
    List<Slice> getSlices(String storyKey);

    /** Create a slice (subtask) under a story; returns the materialized slice. */
    Slice createSlice(String storyKey, NewSlice newSlice);

    /** Set a structured field on a work item (story or slice). */
    void setField(String key, String field, String value);

    /** Post a comment on a work item. */
    void comment(String key, String body);

    /**
     * File a linked defect issue on a story (used by the verify phase — a defect
     * is a top-level issue, not a comment, since the story may be terminal).
     *
     * @return the new defect issue's key
     */
    String fileDefect(String storyKey, String summary, String description);
}
