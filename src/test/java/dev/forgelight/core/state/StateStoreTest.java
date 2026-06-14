package dev.forgelight.core.state;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Exercises the {@link StateStore} public API against a <strong>real temporary
 * SQLite file</strong> (JUnit {@link TempDir}), round-tripping each core entity.
 *
 * <p>Covers issue 03 acceptance criteria: open-or-create applies migrations;
 * the core entity tables exist and round-trip; the store records execution state
 * only. Migration idempotency is asserted in {@link MigrationsTest}.
 */
class StateStoreTest {

    @TempDir
    Path tempDir;

    private Path dbFile() {
        return tempDir.resolve("forgelight.db");
    }

    @Test
    void openOrCreateCreatesTheDatabaseFileAndAppliesMigrations() {
        Path db = dbFile();
        assertThat(db).doesNotExist();

        try (StateStore store = StateStore.openOrCreate(db)) {
            // A working insert proves the migrated schema exists.
            store.createStory("PAY-1382", "plan");
        }

        assertThat(db).exists();
    }

    @Test
    void storyRoundTrips() {
        try (StateStore store = StateStore.openOrCreate(dbFile())) {
            Story created = store.createStory("PAY-1382", "plan");

            Optional<Story> found = store.findStory("PAY-1382");

            assertThat(found).isPresent();
            assertThat(found.get().key()).isEqualTo("PAY-1382");
            assertThat(found.get().phase()).isEqualTo("plan");
            assertThat(found.get().createdAt()).isEqualTo(created.createdAt());
            assertThat(found.get().updatedAt()).isEqualTo(created.updatedAt());
        }
    }

    @Test
    void listStoriesReturnsAllCreated() {
        try (StateStore store = StateStore.openOrCreate(dbFile())) {
            store.createStory("PAY-1", "plan");
            store.createStory("PAY-2", "implement");

            List<Story> stories = store.listStories();

            assertThat(stories).extracting(Story::key).containsExactlyInAnyOrder("PAY-1", "PAY-2");
        }
    }

    @Test
    void runRoundTripsIncludingResolvedPromptArtifact() {
        try (StateStore store = StateStore.openOrCreate(dbFile())) {
            store.createStory("PAY-1382", "implement");

            Run created = store.createRun(
                    "PAY-1382",
                    "PAY-1383",
                    "claude-opus-4-8",
                    "started",
                    "You are implementing slice PAY-1383 ... (fully-resolved prompt)",
                    1.23,
                    "abc123sha");

            Optional<Run> found = store.findRun(created.id());

            assertThat(found).isPresent();
            Run run = found.get();
            assertThat(run.id()).isEqualTo(created.id());
            assertThat(run.storyKey()).isEqualTo("PAY-1382");
            assertThat(run.sliceKey()).isEqualTo("PAY-1383");
            assertThat(run.model()).isEqualTo("claude-opus-4-8");
            assertThat(run.status()).isEqualTo("started");
            assertThat(run.promptArtifact()).contains("fully-resolved prompt");
            assertThat(run.costUsd()).isEqualTo(1.23);
            assertThat(run.checkpointSha()).isEqualTo("abc123sha");
            assertThat(run.startedAt()).isEqualTo(created.startedAt());
            assertThat(run.stoppedAt()).isNull();
        }
    }

    @Test
    void runStoresNullableCostAndSlice() {
        try (StateStore store = StateStore.openOrCreate(dbFile())) {
            store.createStory("PAY-1382", "plan");

            Run created = store.createRun("PAY-1382", null, "claude-opus-4-8", "started", "prompt", null, null);

            Run run = store.findRun(created.id()).orElseThrow();
            assertThat(run.sliceKey()).isNull();
            assertThat(run.costUsd()).isNull();
            assertThat(run.checkpointSha()).isNull();
        }
    }

    @Test
    void listRunsReturnsAStorysRunsInOrder() {
        try (StateStore store = StateStore.openOrCreate(dbFile())) {
            store.createStory("PAY-1382", "implement");
            Run first = store.createRun("PAY-1382", "PAY-1383", "m", "started", "p1", null, null);
            Run second = store.createRun("PAY-1382", "PAY-1384", "m", "started", "p2", null, null);

            List<Run> runs = store.listRuns("PAY-1382");

            assertThat(runs).extracting(Run::id).containsExactly(first.id(), second.id());
        }
    }

    @Test
    void gateRoundTrips() {
        try (StateStore store = StateStore.openOrCreate(dbFile())) {
            store.createStory("PAY-1382", "review");

            Gate created = store.createGate("PAY-1382", "PAY-1383", "planned", "awaiting-approval");

            Optional<Gate> found = store.findGate(created.id());

            assertThat(found).isPresent();
            Gate gate = found.get();
            assertThat(gate.id()).isEqualTo(created.id());
            assertThat(gate.storyKey()).isEqualTo("PAY-1382");
            assertThat(gate.sliceKey()).isEqualTo("PAY-1383");
            assertThat(gate.kind()).isEqualTo("planned");
            assertThat(gate.state()).isEqualTo("awaiting-approval");
            assertThat(gate.createdAt()).isEqualTo(created.createdAt());
        }
    }

    @Test
    void workspaceAndWorktreesRoundTrip() {
        try (StateStore store = StateStore.openOrCreate(dbFile())) {
            store.createStory("PAY-1382", "implement");

            Workspace workspace = store.createWorkspace("PAY-1382", "PAY-1383", "/tmp/forgelight/PAY-1383");
            Worktree contracts = store.createWorktree(
                    workspace.id(), "contracts", "/tmp/forgelight/PAY-1383/contracts", "forgelight/slice/PAY-1383");
            Worktree service = store.createWorktree(
                    workspace.id(), "service", "/tmp/forgelight/PAY-1383/service", "forgelight/slice/PAY-1383");

            Optional<Workspace> foundWorkspace = store.findWorkspace(workspace.id());
            assertThat(foundWorkspace).isPresent();
            assertThat(foundWorkspace.get().storyKey()).isEqualTo("PAY-1382");
            assertThat(foundWorkspace.get().sliceKey()).isEqualTo("PAY-1383");
            assertThat(foundWorkspace.get().parentDir()).isEqualTo("/tmp/forgelight/PAY-1383");

            List<Worktree> worktrees = store.listWorktrees(workspace.id());
            assertThat(worktrees).extracting(Worktree::id).containsExactly(contracts.id(), service.id());
            assertThat(worktrees).extracting(Worktree::repoName).containsExactly("contracts", "service");
            assertThat(worktrees).allSatisfy(wt ->
                    assertThat(wt.branch()).isEqualTo("forgelight/slice/PAY-1383"));
        }
    }

    @Test
    void phaseTransitionsRoundTripInOrder() {
        try (StateStore store = StateStore.openOrCreate(dbFile())) {
            store.createStory("PAY-1382", "plan");

            store.recordPhaseTransition("PAY-1382", null, "plan");
            store.recordPhaseTransition("PAY-1382", "plan", "implement");
            store.recordPhaseTransition("PAY-1382", "implement", "review");

            List<PhaseTransition> transitions = store.listPhaseTransitions("PAY-1382");

            assertThat(transitions).extracting(PhaseTransition::fromPhase)
                    .containsExactly(null, "plan", "implement");
            assertThat(transitions).extracting(PhaseTransition::toPhase)
                    .containsExactly("plan", "implement", "review");
        }
    }

    @Test
    void findReturnsEmptyForUnknownEntities() {
        try (StateStore store = StateStore.openOrCreate(dbFile())) {
            assertThat(store.findStory("NOPE-1")).isEmpty();
            assertThat(store.findRun(999)).isEmpty();
            assertThat(store.findGate(999)).isEmpty();
            assertThat(store.findWorkspace(999)).isEmpty();
        }
    }

    @Test
    void stateSurvivesReopeningTheSameFile() {
        Path db = dbFile();
        try (StateStore store = StateStore.openOrCreate(db)) {
            store.createStory("PAY-1382", "plan");
        }

        // Reopen the same single file: data and schema persist; migrations are a no-op.
        try (StateStore store = StateStore.openOrCreate(db)) {
            assertThat(store.findStory("PAY-1382")).isPresent();
        }
    }
}
