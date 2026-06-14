package dev.forgelight.registry;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * The role a {@link RepoEntry repo} plays in the {@link Registry}.
 *
 * <p>Exactly the five canonical roles from the CLAUDE.md glossary. Role-driven
 * behavior (contracts-first scheduling, qa-automation in verify, knowledge-repo
 * conventions) keys off this enum, so an unknown role is a fail-fast error
 * (acceptance criterion: "unknown role yields a precise, location-aware error").
 */
public enum RepoRole {
    SERVICE,
    CLIENT,
    CONTRACTS,
    QA_AUTOMATION,
    KNOWLEDGE;

    /**
     * Parses a role from its {@code forgelight.yaml} spelling. Roles are written
     * in kebab/lower case in config (e.g. {@code qa-automation}); this maps that
     * onto the enum constant.
     *
     * @param raw the value as written in the YAML
     * @return the matching role
     * @throws IllegalArgumentException if {@code raw} is not one of the five roles
     */
    public static RepoRole fromConfig(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException(
                    "repo role is required; expected one of " + allowedValues());
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        try {
            return RepoRole.valueOf(normalized);
        } catch (IllegalArgumentException ignored) {
            throw new IllegalArgumentException(
                    "unknown repo role '" + raw + "'; expected one of " + allowedValues());
        }
    }

    /** The set of accepted config spellings, for error messages. */
    public static String allowedValues() {
        return Arrays.stream(values())
                .map(r -> r.name().toLowerCase(Locale.ROOT).replace('_', '-'))
                .collect(Collectors.joining(", ", "[", "]"));
    }
}
