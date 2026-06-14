package dev.forgelight.registry;

/**
 * A deployment target the verify phase runs against (dev first). M0 represents
 * it in the model but does not yet use it (PRD: "verify has its targets
 * configured even though M0 does not use them yet").
 *
 * @param name                the environment name (the YAML map key)
 * @param baseUrl             the base URL of the environment (required)
 * @param deploymentDetection how the factory detects a deployment landed
 *                            (e.g. {@code gitlab-deployments}, {@code poll-health})
 */
public record Environment(
        String name,
        String baseUrl,
        String deploymentDetection
) {
}
