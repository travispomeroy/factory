package dev.forgelight.architecture.fixture;

import dev.forgelight.adapters.tracker.jira.JiraTrackerStub;

/**
 * Negative tripwire fixture for {@code SeamConformanceTest} (ADR-0030): a
 * non-wiring class that directly imports a concrete adapter. The conformance rule
 * MUST reject this; if it ever passes, the rule has gone vacuous. This class is
 * never wired into the app and exists only to keep the rule honest.
 */
public class ConcreteImportingClass {

    private final JiraTrackerStub tracker = new JiraTrackerStub();

    public JiraTrackerStub tracker() {
        return tracker;
    }
}
