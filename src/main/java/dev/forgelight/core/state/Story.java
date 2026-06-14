package dev.forgelight.core.state;

import java.time.Instant;

/**
 * A {@code Story} is one Jira issue handed over by a human (e.g. {@code PAY-1382})
 * — the umbrella for everything the factory does. The internal store records only
 * the story's <em>execution state</em>: its current {@link #phase()} and lifecycle
 * timestamps. Jira remains the system of record for the plan itself.
 *
 * @param key       the top-level Jira work-item key (the primary identity)
 * @param phase     the current lifecycle phase (plan, implement, review, publish, verify)
 * @param createdAt when the store first recorded this story
 * @param updatedAt when the store last updated this story's execution state
 */
public record Story(
        String key,
        String phase,
        Instant createdAt,
        Instant updatedAt) {
}
