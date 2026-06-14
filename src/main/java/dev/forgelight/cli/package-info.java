/**
 * Spring Shell CLI surface (ADR-0004). Commands operate over the core API, not
 * directly over SQLite or git. The full command set is registered from slice 01;
 * later slices replace individual stubs in {@link dev.forgelight.cli.commands}
 * with real behavior.
 */
package dev.forgelight.cli;
