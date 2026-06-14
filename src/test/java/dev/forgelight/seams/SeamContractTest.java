package dev.forgelight.seams;

import dev.forgelight.adapters.docs.Docs;
import dev.forgelight.adapters.knowledge.KnowledgeStore;
import dev.forgelight.agent.AgentInvocation;
import dev.forgelight.agent.AgentOutcome;
import dev.forgelight.agent.AgentRunner;
import dev.forgelight.agent.ModelRole;
import dev.forgelight.agent.TokenUsage;
import dev.forgelight.executor.Executor;
import dev.forgelight.executor.GitState;
import dev.forgelight.executor.RunResult;
import dev.forgelight.gates.Channel;
import dev.forgelight.gates.GateDecision;
import dev.forgelight.gates.GateRequest;
import dev.forgelight.gates.Notification;
import dev.forgelight.registry.Environment;
import dev.forgelight.registry.Environments;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Drives the remaining seams through in-memory fakes (no live services), proving
 * each interface is honest and usable and that the key ADR-mandated shapes hold:
 * {@code AgentRunner} exposes usage + cost and a per-role model, and
 * {@code Executor} uses {@code execute(workspaceDir, invocation, env)} (ADR-0005,
 * ADR-0024).
 */
class SeamContractTest {

    @Test
    void agentRunnerExposesUsageCostAndPerRoleModel() {
        AgentRunner runner = (workspaceDir, invocation, env) ->
                new AgentOutcome(
                        AgentOutcome.Status.COMPLETED,
                        new TokenUsage(100, 50, 0, 0),
                        new BigDecimal("0.0123"),
                        "done [" + invocation.model() + "/" + invocation.role() + "]");

        AgentInvocation invocation =
                AgentInvocation.of("do the slice", ModelRole.IMPLEMENTER, "claude-opus-4-8");

        AgentOutcome outcome = runner.run(Path.of("."), invocation, Map.of("ANTHROPIC_API_KEY", "x"));

        assertThat(invocation.role()).isEqualTo(ModelRole.IMPLEMENTER);
        assertThat(invocation.model()).isEqualTo("claude-opus-4-8");
        assertThat(outcome.usage().totalTokens()).isEqualTo(150);
        assertThat(outcome.costUsd()).isEqualByComparingTo("0.0123");
        assertThat(outcome.isSuccess()).isTrue();
        assertThat(outcome.finalText()).contains("claude-opus-4-8", "IMPLEMENTER");
    }

    @Test
    void executorUsesTheWorkspaceInvocationEnvContract() {
        Path[] seen = new Path[1];
        Executor executor = (workspaceDir, agentInvocation, env) -> {
            seen[0] = workspaceDir;
            AgentOutcome outcome = new AgentOutcome(
                    AgentOutcome.Status.COMPLETED, TokenUsage.none(), BigDecimal.ZERO, "ok");
            return new RunResult(0, outcome, new GitState("deadbeef", agentInvocation.role().name(), false));
        };

        RunResult result = executor.execute(
                Path.of("/tmp/ws"),
                AgentInvocation.of("p", ModelRole.SLICE_CRITIC, "haiku"),
                Map.of());

        assertThat(seen[0]).isEqualTo(Path.of("/tmp/ws"));
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.gitState().headCommit()).isEqualTo("deadbeef");
    }

    @Test
    void channelDeliversNotificationsAndCollectsDecisions() {
        var delivered = new java.util.ArrayList<String>();
        Channel channel = new Channel() {
            @Override
            public void notify(Notification notification) {
                delivered.add(notification.level() + ":" + notification.message());
            }

            @Override
            public GateDecision requestDecision(GateRequest request) {
                return request.kind() == GateRequest.Kind.ESCALATED
                        ? GateDecision.REJECT
                        : GateDecision.APPROVE;
            }
        };

        channel.notify(new Notification("PAY-1382", Notification.Level.INFO, "planning"));
        GateDecision planned = channel.requestDecision(
                new GateRequest("g1", "PAY-1382", GateRequest.Kind.PLANNED, "checkpoint", "..."));
        GateDecision escalated = channel.requestDecision(
                new GateRequest("g2", "PAY-1382", GateRequest.Kind.ESCALATED, "budget", "..."));

        assertThat(delivered).containsExactly("INFO:planning");
        assertThat(planned).isEqualTo(GateDecision.APPROVE);
        assertThat(escalated).isEqualTo(GateDecision.REJECT);
    }

    @Test
    void docsKnowledgeAndEnvironmentsSeamsAreDrivable() {
        Docs docs = new Docs() {
            @Override
            public Page publishPage(String space, String title, String content) {
                return new Page("p1", space, title, "");
            }

            @Override
            public Optional<Page> getPage(String space, String title) {
                return Optional.of(new Page("p1", space, title, ""));
            }
        };
        assertThat(docs.publishPage("ENG", "Receipt", "body").id()).isEqualTo("p1");
        assertThat(docs.getPage("ENG", "Receipt")).isPresent();

        KnowledgeStore knowledge = new KnowledgeStore() {
            @Override
            public Optional<String> read(String path) {
                return Optional.of("ORG-CONTEXT body");
            }

            @Override
            public List<Artifact> list(Kind kind) {
                return List.of(new Artifact(kind, "docs/adr/0001.md", "First org ADR"));
            }

            @Override
            public void propose(String path, String content) {
                // no-op fake
            }
        };
        assertThat(knowledge.read("ORG-CONTEXT.md")).contains("ORG-CONTEXT body");
        assertThat(knowledge.list(KnowledgeStore.Kind.ORG_ADR)).hasSize(1);

        Environments environments = new Environments() {
            @Override
            public List<Environment> all() {
                return List.of(new Environment("dev", "https://dev.example", "gitlab-deployments"));
            }

            @Override
            public Optional<Environment> byName(String name) {
                return all().stream().filter(e -> e.name().equals(name)).findFirst();
            }
        };
        assertThat(environments.all()).hasSize(1);
        assertThat(environments.byName("dev")).map(Environment::baseUrl)
                .contains("https://dev.example");
        assertThat(environments.byName("prod")).isEmpty();
    }
}
