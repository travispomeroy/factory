package dev.forgelight.adapters.tracker;

import dev.forgelight.adapters.tracker.jira.JiraTrackerStub;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Contract test for the {@code Tracker} seam, driving the M0 Jira stub through
 * the {@link Tracker} interface only — no live services. The variable is typed as
 * the interface to prove dependents never need the concrete type.
 */
class TrackerContractTest {

    private final JiraTrackerStub stub = new JiraTrackerStub()
            .seedStory(new Story("PAY-1382", "Add idempotency keys", "In Progress"));
    private final Tracker tracker = stub;

    @Test
    void readsASeededStory() {
        assertThat(tracker.getStory("PAY-1382"))
                .contains(new Story("PAY-1382", "Add idempotency keys", "In Progress"));
        assertThat(tracker.getStory("NOPE-1")).isEmpty();
    }

    @Test
    void createsSlicesThatRehydrateWithTheirStructuredFields() {
        Slice created = tracker.createSlice("PAY-1382", new NewSlice(
                "Contracts: idempotency header",
                Slice.Execution.AFK,
                List.of(),
                List.of("contracts")));

        assertThat(created.storyKey()).isEqualTo("PAY-1382");
        assertThat(created.execution()).isEqualTo(Slice.Execution.AFK);
        assertThat(created.repos()).containsExactly("contracts");

        // The dependency graph is rehydratable from the tracker (CLAUDE.md invariant).
        List<Slice> slices = tracker.getSlices("PAY-1382");
        assertThat(slices).extracting(Slice::key).containsExactly(created.key());
        assertThat(slices.getFirst().blockedBy()).isEmpty();
    }

    @Test
    void recordsFieldsAndComments() {
        tracker.setField("PAY-1382", "autonomy", "green");
        tracker.comment("PAY-1382", "Receipt posted");

        assertThat(stub.field("PAY-1382", "autonomy")).contains("green");
        assertThat(stub.comments("PAY-1382")).containsExactly("Receipt posted");
    }

    @Test
    void filesADefectAsATopLevelIssueNotAComment() {
        String defectKey = tracker.fileDefect("PAY-1382", "Boom", "stacktrace");

        Optional<Story> defect = tracker.getStory(defectKey);
        assertThat(defect).isPresent();
        assertThat(defect.get().summary()).isEqualTo("Boom");
    }
}
