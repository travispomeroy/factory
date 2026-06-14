package dev.forgelight.gates;

/**
 * A human's decision at a gate. {@code REVISE} routes the agent back with
 * feedback, making HITL useful rather than binary (CLAUDE.md gate model).
 */
public enum GateDecision {
    APPROVE,
    REJECT,
    REVISE
}
