package dev.forgelight.core.state;

import java.time.Instant;

/**
 * A {@code Run} is one agent invocation: a prompt, an iteration loop, an outcome,
 * and a cost (ADR-0005). The store keeps the fully-resolved prompt artifact
 * ({@link #promptArtifact()}) so that {@code show-prompt} and audit work once runs
 * exist in M1, plus the run's outcome, token/dollar cost, and the checkpoint SHA
 * used by crash recovery (ADR-0006).
 *
 * @param id             store-assigned run identity
 * @param storyKey       the owning story's top-level key
 * @param sliceKey       the slice (Jira subtask) key this run worked, if any
 * @param model          the model used for this invocation (the FinOps lever)
 * @param status         run status (e.g. {@code started}, {@code stopped})
 * @param promptArtifact the stored, fully-resolved prompt sent to the agent
 * @param costUsd        the run's dollar cost where known, else {@code null}
 * @param checkpointSha  the completed-run checkpoint SHA recorded at stop, else {@code null}
 * @param startedAt      when the run started
 * @param stoppedAt      when the run stopped, else {@code null} for an in-flight run
 */
public record Run(
        long id,
        String storyKey,
        String sliceKey,
        String model,
        String status,
        String promptArtifact,
        Double costUsd,
        String checkpointSha,
        Instant startedAt,
        Instant stoppedAt) {
}
