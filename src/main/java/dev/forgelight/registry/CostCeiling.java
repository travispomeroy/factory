package dev.forgelight.registry;

/**
 * The per-story cost ceiling (ADR-0009): a scheduling stop, not a kill. When
 * cumulative story cost reaches {@link #perStoryUsd}, no new runs start and an
 * escalated budget gate opens. A {@link #softThresholdPct soft threshold} fires
 * a {@code notify} event first.
 *
 * @param perStoryUsd      the per-story dollar ceiling (required, &gt; 0)
 * @param softThresholdPct the fraction (0&ndash;1) of the ceiling at which to notify;
 *                         defaults to {@code 0.8} when unspecified
 */
public record CostCeiling(
        double perStoryUsd,
        double softThresholdPct
) {
    /** The default soft-notify threshold (80% of the ceiling), per ADR-0009. */
    public static final double DEFAULT_SOFT_THRESHOLD_PCT = 0.8;
}
