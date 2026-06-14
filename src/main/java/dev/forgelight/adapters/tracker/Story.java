package dev.forgelight.adapters.tracker;

/**
 * A top-level work item handed to the factory — a Story (or bug/defect/spike).
 * The umbrella for everything below it. Read through the {@link Tracker} seam.
 *
 * @param key     the tracker key (e.g. {@code PAY-1382})
 * @param summary the issue summary
 * @param status  the tracker status string (e.g. {@code In Progress})
 */
public record Story(String key, String summary, String status) {
}
