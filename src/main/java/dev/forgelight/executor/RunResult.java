package dev.forgelight.executor;

import dev.forgelight.agent.AgentOutcome;

/**
 * The {@code runResult} of the {@link Executor} contract (ADR-0024): the process
 * result (exit code, the parsed agent outcome with stream-json usage/cost) plus
 * the workspace's resulting git state. Everything the orchestrator needs to
 * decide the run's next step comes back here; nothing leaks via host-global side
 * channels.
 *
 * @param exitCode the backend process exit code (0 = clean)
 * @param outcome  the agent outcome (usage, cost, status) parsed from the run
 * @param gitState the workspace git state after the run
 */
public record RunResult(int exitCode, AgentOutcome outcome, GitState gitState) {

    public boolean isSuccess() {
        return exitCode == 0 && outcome != null && outcome.isSuccess();
    }
}
