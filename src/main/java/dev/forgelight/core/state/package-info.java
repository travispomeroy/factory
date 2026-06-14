/**
 * SQLite state store and append-only event log: stories, runs, gates,
 * workspaces, phase transitions. The event log is complete-from-day-one and
 * strictly append-only with monotonic ordering (M0 slices 03, 04, 09).
 */
package dev.forgelight.core.state;
