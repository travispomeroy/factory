package dev.forgelight.gates;

/**
 * The {@code Channel} seam (terminal v1): the plugin that delivers notifications
 * and gate requests to humans and collects gate decisions. Gates are state;
 * channels are adapters — the broker owns the durable gate record, the channel
 * only delivers and collects (CLAUDE.md gate model). Slack/Teams are M6
 * implementations of the same seam.
 *
 * <p>No code outside the wiring layer may import a concrete channel (ArchUnit,
 * ADR-0030).
 */
public interface Channel {

    /** Deliver a one-way notification (no decision expected). */
    void notify(Notification notification);

    /**
     * Deliver a gate request and block until the human responds (the terminal
     * channel prompts at the console; detached channels poll the broker).
     *
     * @return the human's decision
     */
    GateDecision requestDecision(GateRequest request);
}
