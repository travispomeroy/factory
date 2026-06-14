package dev.forgelight.agent;

import java.util.List;
import java.util.Map;

/**
 * A single agent run request: the prompt, the role (which determines the model),
 * the explicit model id to pass to {@code claude --model}, and bounds on the
 * inner agentic loop (ADR-0005). This is the {@code agentInvocation} parameter of
 * the {@link dev.forgelight.executor.Executor} contract (ADR-0024); it is pure
 * data carrying no state — all state lives in the workspace dir.
 *
 * @param prompt          the assembled prompt (orchestrator does context assembly)
 * @param role            the lifecycle role this run plays
 * @param model           concrete model id for {@code claude --model} (FinOps lever)
 * @param allowedTools    optional tool allowlist passed to the CLI; empty = default
 * @param maxTurns        upper bound on the inner agentic loop (0 = backend default)
 * @param settings        extra workspace-local settings keys (never host-global)
 */
public record AgentInvocation(
        String prompt,
        ModelRole role,
        String model,
        List<String> allowedTools,
        int maxTurns,
        Map<String, String> settings) {

    public AgentInvocation {
        allowedTools = allowedTools == null ? List.of() : List.copyOf(allowedTools);
        settings = settings == null ? Map.of() : Map.copyOf(settings);
    }

    public static AgentInvocation of(String prompt, ModelRole role, String model) {
        return new AgentInvocation(prompt, role, model, List.of(), 0, Map.of());
    }
}
