package dev.forgelight.core.state;

import java.time.Instant;

/**
 * A {@code Gate} is a durable point where the lifecycle waits for a human decision
 * (planned or escalated). This slice persists the gate record and its
 * {@code awaiting-approval} state; the atomic {@code awaiting → decided} decision
 * transition (ADR-0023) is built in a later slice.
 *
 * @param id        store-assigned gate identity
 * @param storyKey  the owning story's top-level key
 * @param sliceKey  the slice this gate concerns, if any
 * @param kind      gate kind (e.g. {@code planned}, {@code escalated})
 * @param state     gate state (e.g. {@code awaiting-approval}, {@code decided})
 * @param createdAt when the gate was opened
 */
public record Gate(
        long id,
        String storyKey,
        String sliceKey,
        String kind,
        String state,
        Instant createdAt) {
}
