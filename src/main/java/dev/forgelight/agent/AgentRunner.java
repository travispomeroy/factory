package dev.forgelight.agent;

import java.nio.file.Path;
import java.util.Map;

/**
 * The {@code AgentRunner} seam. The v1 implementation drives Claude Code via the
 * {@code claude} CLI as a subprocess (ADR-0005). A run is one agent invocation
 * (the ubiquitous-language term <em>Run</em>): a prompt, an inner iteration loop,
 * an outcome, and a cost.
 *
 * <p>The runner returns token counts and run cost ({@link AgentOutcome}) and
 * accepts a model parameter per role ({@link AgentInvocation#model()} /
 * {@link AgentInvocation#role()}) — the FinOps lever. It owns only the inner-run
 * mechanics; the outer verify-and-continue loop lives in the orchestrator.
 *
 * <p>No code outside the wiring layer may import the concrete backend; depend on
 * this interface (enforced by the ArchUnit conformance rule, ADR-0030).
 */
public interface AgentRunner {

    /**
     * Run one agent invocation in the given workspace.
     *
     * @param workspaceDir the run's working directory; carries all state and all
     *                     workspace-local agent config (ADR-0024)
     * @param invocation   the prompt, role, model, and inner-loop bounds
     * @param env          environment for the run (e.g. the Anthropic key —
     *                     ADR-0010 axis 1); never host-global config
     * @return the outcome with token usage and dollar cost
     */
    AgentOutcome run(Path workspaceDir, AgentInvocation invocation, Map<String, String> env);
}
