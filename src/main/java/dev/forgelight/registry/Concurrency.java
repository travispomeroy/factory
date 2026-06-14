package dev.forgelight.registry;

/**
 * Concurrency caps for the orchestrator's run scheduler (ADR-0009). The real
 * limiter is concurrent {@code claude} subprocesses: a global
 * {@link java.util.concurrent.Semaphore} bounds {@link #global}, with a nested
 * {@link #perStory} permit.
 *
 * @param global   the maximum concurrent runs across all stories (required, &gt; 0)
 * @param perStory the maximum concurrent runs for a single story (required, &gt; 0)
 */
public record Concurrency(
        int global,
        int perStory
) {
}
