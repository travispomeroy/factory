package dev.forgelight.agent;

import java.math.BigDecimal;

/**
 * The result of one agent run: how the run terminated, what it cost, and the
 * agent's final textual result. Token counts and the dollar figure are parsed
 * from the CLI's {@code stream-json} ({@code total_cost_usd}, token breakdown)
 * per ADR-0005. Note: the "completion signal" the orchestrator's outer
 * verify-and-continue loop checks is "agent stopped AND checks pass", not a
 * sentinel here — this record only reports how the single run ended.
 *
 * @param status     how the run terminated
 * @param usage      token breakdown for the run
 * @param costUsd    {@code total_cost_usd} reported by the CLI
 * @param finalText  the agent's final message text (may be empty)
 */
public record AgentOutcome(
        Status status,
        TokenUsage usage,
        BigDecimal costUsd,
        String finalText) {

    public enum Status {
        /** The agent stopped of its own accord (normal completion). */
        COMPLETED,
        /** The inner loop hit its max-turns bound. */
        MAX_TURNS,
        /** The run timed out. */
        TIMED_OUT,
        /** The backend process errored. */
        ERROR
    }

    public boolean isSuccess() {
        return status == Status.COMPLETED;
    }
}
