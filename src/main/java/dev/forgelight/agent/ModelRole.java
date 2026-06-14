package dev.forgelight.agent;

/**
 * The role an agent run plays in the lifecycle. Each role may be routed to a
 * different model — the FinOps lever (ADR-0005, design.md §11): cheap models for
 * critics/narration/retro, the frontier model for implementers and story review.
 * The role-to-model mapping is registry config; the {@link AgentRunner} accepts a
 * concrete model id per invocation.
 */
public enum ModelRole {
    IMPLEMENTER,
    SLICE_CRITIC,
    STORY_REVIEW,
    REBASE,
    PLANNER,
    NARRATION,
    RETRO
}
