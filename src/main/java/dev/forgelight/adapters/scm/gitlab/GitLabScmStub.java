package dev.forgelight.adapters.scm.gitlab;

import dev.forgelight.adapters.scm.Deployment;
import dev.forgelight.adapters.scm.MergeRequest;
import dev.forgelight.adapters.scm.NewMergeRequest;
import dev.forgelight.adapters.scm.Scm;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * M0 stub of the {@code Scm} seam. Honors the contract entirely in memory with
 * <b>no network calls</b> — the real GitLab adapter is wired in M1. MRs and MR
 * dependencies are recorded locally; deployments default to empty (none observed)
 * since detecting a deployment requires a live GitLab in M5+.
 *
 * <p>This is the concrete adapter; only the wiring layer may import it directly
 * (ArchUnit, ADR-0030). Everything else depends on {@link Scm}.
 */
public class GitLabScmStub implements Scm {

    private record MrKey(String repo, String id) {
    }

    private final Map<MrKey, MergeRequest> mrs = new LinkedHashMap<>();
    private final Map<MrKey, List<String>> dependencies = new LinkedHashMap<>();
    private final Map<String, List<Deployment>> deployments = new LinkedHashMap<>();
    private final AtomicInteger mrSeq = new AtomicInteger();

    /** Seed a deployment so verify-trigger reads can be driven in tests. */
    public GitLabScmStub seedDeployment(Deployment deployment) {
        deployments.computeIfAbsent(
                deployment.repo() + "@" + deployment.environment(), k -> new ArrayList<>())
                .add(deployment);
        return this;
    }

    @Override
    public MergeRequest openMergeRequest(NewMergeRequest request) {
        String id = "!" + mrSeq.incrementAndGet();
        MergeRequest mr = new MergeRequest(
                id, request.repo(), request.sourceBranch(), request.targetBranch(), "");
        mrs.put(new MrKey(request.repo(), id), mr);
        return mr;
    }

    @Override
    public Optional<MergeRequest> getMergeRequest(String repo, String mrId) {
        return Optional.ofNullable(mrs.get(new MrKey(repo, mrId)));
    }

    @Override
    public void addMergeRequestDependency(String repo, String dependentMrId, String blockingMrId) {
        dependencies.computeIfAbsent(new MrKey(repo, dependentMrId), k -> new ArrayList<>())
                .add(blockingMrId);
    }

    @Override
    public List<Deployment> getDeployments(String repo, String environment) {
        return List.copyOf(deployments.getOrDefault(repo + "@" + environment, List.of()));
    }

    // --- read-side helper for tests (not part of the seam) ---

    public List<String> dependenciesOf(String repo, String mrId) {
        return List.copyOf(dependencies.getOrDefault(new MrKey(repo, mrId), List.of()));
    }
}
