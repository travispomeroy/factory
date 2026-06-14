/**
 * Gate broker: durable gate records (the orchestrator writes
 * {@code awaiting-approval}; first-writer-wins on decision, ADR-0023) and the
 * channel plugin API. Gates are state; channels are adapters (M0 slice 09).
 */
package dev.forgelight.gates;
