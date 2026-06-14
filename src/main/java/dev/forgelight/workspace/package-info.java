/**
 * Multi-repo worktree manager: creates a workspace as a parent directory with
 * one git worktree per touched repo (uniform even at N=1, ADR-0002), on the
 * slice branch cut from the story branch. Handles list, prune, and
 * crash-recovery reconciliation by observation against {@code git worktree list}
 * (ADR-0006). All agent config is written workspace-local (ADR-0024). The
 * highest-risk M0 component (slices 07, 08).
 */
package dev.forgelight.workspace;
