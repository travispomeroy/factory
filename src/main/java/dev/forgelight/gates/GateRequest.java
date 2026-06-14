package dev.forgelight.gates;

/**
 * A request for a human decision at a gate, delivered to a human via a
 * {@link Channel}. Gates are state (the broker writes the durable record);
 * channels are adapters that deliver this request and collect the
 * {@link GateDecision}.
 *
 * @param gateId    the durable gate record id (broker-assigned)
 * @param storyKey  the story the gate belongs to
 * @param kind      planned checkpoint vs. escalation
 * @param summary   a one-line description of what is awaiting approval
 * @param detail    the body shown to the human (diff summary, plan-of-attack, …)
 */
public record GateRequest(
        String gateId,
        String storyKey,
        Kind kind,
        String summary,
        String detail) {

    /** Planned touchpoints never affect the autonomy score; escalations do. */
    public enum Kind {PLANNED, ESCALATED}
}
