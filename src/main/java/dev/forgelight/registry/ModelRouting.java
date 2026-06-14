package dev.forgelight.registry;

import java.util.Map;
import java.util.Optional;

/**
 * Model-per-role routing — the FinOps lever (ADR-0005: model per role is the
 * {@code --model} flag per invocation). M0 may ship one model, but the routing
 * table exists in config from the start.
 *
 * @param defaultModel the fallback model when a role has no explicit mapping (required)
 * @param byRole       explicit per-role model overrides (may be empty)
 */
public record ModelRouting(
        String defaultModel,
        Map<RepoRole, String> byRole
) {
    public ModelRouting {
        byRole = byRole == null ? Map.of() : Map.copyOf(byRole);
    }

    /**
     * Resolves the model for a role: the explicit per-role mapping if present,
     * otherwise the {@link #defaultModel}.
     */
    public String modelFor(RepoRole role) {
        return Optional.ofNullable(byRole.get(role)).orElse(defaultModel);
    }
}
