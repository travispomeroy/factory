package dev.forgelight.adapters.scm;

/**
 * A deployment observed via the SCM deployments/environments API. The verify
 * phase's designed-for upgrade path from explicit {@code forgelight verify} to
 * automatic triggering (design.md §11) reads these.
 *
 * @param repo        the repo (registry repo id)
 * @param environment the environment name (e.g. {@code dev})
 * @param ref         the deployed git ref/sha
 * @param status      the deployment status string
 */
public record Deployment(String repo, String environment, String ref, String status) {
}
