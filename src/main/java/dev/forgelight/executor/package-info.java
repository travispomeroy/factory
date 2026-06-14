/**
 * {@code Executor} seam and its v1 local-process backend. The contract is
 * {@code execute(workspaceDir, agentInvocation, env) -> runResult}: the
 * workspace dir carries all state so a future Docker executor slots in
 * unchanged (ADR-0024).
 */
package dev.forgelight.executor;
