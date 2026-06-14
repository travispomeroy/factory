package dev.forgelight.registry;

import java.util.List;
import java.util.Optional;

/**
 * The {@code Environments} seam (config-declared v1). The {@code environments}
 * section of {@code forgelight.yaml} names environments (dev first), their base
 * URLs, and how deployments are detected; the verify phase consumes them
 * (design.md §11). Real verify behavior arrives M5; M0 defines the seam.
 *
 * <p>The element type is the canonical {@link Environment} record loaded by the
 * {@link RegistryLoader} — there is one {@code Environment} concept in the
 * ubiquitous language, not one per slice. The config-declared v1 implementation
 * is backed by the {@link Registry}'s parsed {@code environments} section.
 *
 * <p>No code outside the wiring layer may import a concrete implementation
 * (ArchUnit, ADR-0030).
 */
public interface Environments {

    /** All declared environments, in config order (dev first). */
    List<Environment> all();

    /** Look up a declared environment by name. */
    Optional<Environment> byName(String name);
}
