package dev.forgelight.core.state;

import java.time.Instant;

/**
 * A {@code PhaseTransition} records a story moving from one lifecycle phase to the
 * next (e.g. {@code plan → implement}). It is the durable backing for the
 * per-story phase state machine, making transitions resumable even before the
 * phases do real work.
 *
 * @param id        store-assigned transition identity
 * @param storyKey  the story that transitioned
 * @param fromPhase the phase left, or {@code null} for the initial entry
 * @param toPhase   the phase entered
 * @param at        when the transition occurred
 */
public record PhaseTransition(
        long id,
        String storyKey,
        String fromPhase,
        String toPhase,
        Instant at) {
}
