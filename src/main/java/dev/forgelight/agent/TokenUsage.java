package dev.forgelight.agent;

/**
 * Token breakdown parsed from the {@code claude} CLI's {@code stream-json}
 * output (ADR-0005). Feeds the receipt's cost figure and the value ledger.
 *
 * @param inputTokens         non-cached input tokens billed
 * @param outputTokens        output tokens billed
 * @param cacheReadTokens     tokens served from the prompt cache
 * @param cacheCreationTokens tokens written to the prompt cache
 */
public record TokenUsage(
        long inputTokens,
        long outputTokens,
        long cacheReadTokens,
        long cacheCreationTokens) {

    public static TokenUsage none() {
        return new TokenUsage(0, 0, 0, 0);
    }

    public long totalTokens() {
        return inputTokens + outputTokens + cacheReadTokens + cacheCreationTokens;
    }
}
