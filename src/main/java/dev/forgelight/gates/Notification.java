package dev.forgelight.gates;

/**
 * A one-way notification delivered to a human via a {@link Channel} (no decision
 * expected) — phase transitions, run narration, receipts.
 *
 * @param storyKey the story the notification concerns (may be blank for global)
 * @param level    severity/importance
 * @param message  the human-readable message
 */
public record Notification(String storyKey, Level level, String message) {

    public enum Level {INFO, WARN, ERROR}
}
