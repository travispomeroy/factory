package dev.forgelight.registry;

import java.util.Map;

/**
 * Maps ForgeLight's lifecycle transitions onto an org's Jira workflow states
 * (PRD: orgs gating "Done" on QA can remap the terminal transition). Declared
 * in config from M0 even though M0 does not consume it.
 *
 * @param states a mapping of ForgeLight transition name to the Jira workflow
 *               state to move the issue into (e.g. {@code done -> "Done"})
 */
public record JiraWorkflow(
        Map<String, String> states
) {
    public JiraWorkflow {
        states = states == null ? Map.of() : Map.copyOf(states);
    }

    /** The configured Jira state for a ForgeLight transition, if mapped. */
    public String stateFor(String transition) {
        return states.get(transition);
    }
}
