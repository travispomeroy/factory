/**
 * {@code AgentRunner} seam and its v1 Claude Code backend, which drives the
 * {@code claude} CLI as a subprocess (ADR-0005). The runner returns token counts
 * and run cost and accepts a model parameter per role (the FinOps lever); it
 * owns the outer verify-and-continue loop around Claude Code's own inner loop.
 */
package dev.forgelight.agent;
