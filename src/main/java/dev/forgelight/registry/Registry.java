package dev.forgelight.registry;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The validated, immutable factory registry: the configured set of repos the
 * factory may operate on (each with a {@link RepoRole}), plus the environments,
 * concurrency/cost caps, model routing, naming policy, and Jira-workflow mapping
 * that drive the lifecycle.
 *
 * <p>Loaded fail-fast from {@code forgelight.yaml} by {@link RegistryLoader};
 * a malformed or invalid config raises an {@link InvalidRegistryException} with
 * a precise, location-aware message. This record is the single source of
 * configured truth — nothing mutates it after load.
 *
 * @param repos        the declared repos (at least one)
 * @param environments the declared environments (may be empty)
 * @param concurrency  global + per-story concurrency caps (ADR-0009)
 * @param costCeiling  the per-story cost ceiling (ADR-0009)
 * @param modelRouting model-per-role routing (ADR-0005 FinOps lever)
 * @param naming       branch/commit naming policy (ADR-0019 defaults applied)
 * @param jiraWorkflow ForgeLight-transition &rarr; Jira-state mapping
 */
public record Registry(
        List<RepoEntry> repos,
        List<Environment> environments,
        Concurrency concurrency,
        CostCeiling costCeiling,
        ModelRouting modelRouting,
        NamingPolicy naming,
        JiraWorkflow jiraWorkflow
) {
    public Registry {
        repos = List.copyOf(repos);
        environments = List.copyOf(environments);
    }

    /** Looks up a repo by its logical name. */
    public Optional<RepoEntry> repo(String name) {
        return repos.stream().filter(r -> r.name().equals(name)).findFirst();
    }

    /** The repos that play a given {@link RepoRole}. */
    public List<RepoEntry> reposWithRole(RepoRole role) {
        return repos.stream().filter(r -> r.role() == role).toList();
    }

    /** Looks up an environment by name. */
    public Optional<Environment> environment(String name) {
        return environments.stream().filter(e -> e.name().equals(name)).findFirst();
    }

    /** All repos keyed by name (insertion-ordered). */
    public Map<String, RepoEntry> reposByName() {
        return repos.stream().collect(Collectors.toMap(
                RepoEntry::name, Function.identity(), (a, b) -> a, java.util.LinkedHashMap::new));
    }
}
