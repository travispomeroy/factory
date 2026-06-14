/**
 * {@code Tracker} seam, Jira implementation. Jira is the system of record for
 * the plan (slice graph rehydratable from subtasks). M0 ships a stub honoring
 * the interface without calling live services; M1 wires the real adapter.
 */
package dev.forgelight.adapters.tracker.jira;
