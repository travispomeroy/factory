package dev.forgelight.executor;

import dev.forgelight.agent.AgentInvocation;

import java.nio.file.Path;
import java.util.Map;

/**
 * The {@code Executor} seam. The contract is precisely
 * {@code execute(workspaceDir, agentInvocation, env) -> runResult} (ADR-0024):
 *
 * <ul>
 *   <li><b>workspaceDir</b> carries all <em>state</em> — code, git state,
 *       worktrees, and all workspace-local agent configuration. This is the only
 *       stateful coupling, which is why a future Docker executor slots in
 *       unchanged by bind-mounting just this directory.</li>
 *   <li><b>agentInvocation</b> and <b>env</b> cross the boundary as parameters.</li>
 *   <li><b>runResult</b> = process result + the workspace's resulting git state.</li>
 * </ul>
 *
 * <p>Network/registry access is per-executor static config, not part of this
 * contract (ADR-0024). The v1 implementation runs the agent as a local process;
 * Docker is the designed second implementation. No code outside the wiring layer
 * may import a concrete executor (enforced by ArchUnit, ADR-0030).
 */
public interface Executor {

    /**
     * Execute one agent invocation against a workspace.
     *
     * @param workspaceDir     the workspace root — all state lives here (ADR-0024)
     * @param agentInvocation  the prompt, role, model, and inner-loop bounds
     * @param env              run environment (credentials, build-scoped tokens)
     * @return the run result: process exit, agent outcome, and resulting git state
     */
    RunResult execute(Path workspaceDir, AgentInvocation agentInvocation, Map<String, String> env);
}
