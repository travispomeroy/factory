package dev.forgelight.registry;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Loader-level tests for the registry: a valid {@code forgelight.yaml} parses
 * into a fully-populated immutable {@link Registry}; each invalid case yields a
 * precise, location-aware {@link InvalidRegistryException}.
 */
class RegistryLoaderTest {

    private final RegistryLoader loader = new RegistryLoader();

    // ---- valid: full config -------------------------------------------------

    @Test
    void parsesEverySectionOfAValidConfig() {
        Registry registry = loader.load(read("valid-full.yaml"), "valid-full.yaml");

        // repos
        assertThat(registry.repos()).hasSize(3);
        RepoEntry contracts = registry.repo("payments-contracts").orElseThrow();
        assertThat(contracts.role()).isEqualTo(RepoRole.CONTRACTS);
        assertThat(contracts.remote()).isEqualTo("git@gitlab.com:acme/payments-contracts.git");
        assertThat(contracts.check()).isEqualTo("./gradlew check");
        assertThat(contracts.teamConventionsRef()).contains("team-conventions.yaml");
        assertThat(registry.reposWithRole(RepoRole.SERVICE)).hasSize(1);

        // environments
        assertThat(registry.environments()).hasSize(1);
        Environment dev = registry.environment("dev").orElseThrow();
        assertThat(dev.baseUrl()).isEqualTo("https://dev.acme.example");
        assertThat(dev.deploymentDetection()).isEqualTo("gitlab-deployments");

        // concurrency + cost ceiling
        assertThat(registry.concurrency().global()).isEqualTo(4);
        assertThat(registry.concurrency().perStory()).isEqualTo(2);
        assertThat(registry.costCeiling().perStoryUsd()).isEqualTo(25.0);
        assertThat(registry.costCeiling().softThresholdPct()).isEqualTo(0.8);

        // model routing
        assertThat(registry.modelRouting().defaultModel()).isEqualTo("claude-sonnet");
        assertThat(registry.modelRouting().modelFor(RepoRole.CONTRACTS)).isEqualTo("claude-opus");
        assertThat(registry.modelRouting().modelFor(RepoRole.QA_AUTOMATION)).isEqualTo("claude-haiku");
        assertThat(registry.modelRouting().modelFor(RepoRole.SERVICE)).isEqualTo("claude-sonnet");

        // naming policy (explicit here, matches ADR-0019)
        assertThat(registry.naming().storyBranchPattern()).isEqualTo("forgelight/story/{key}");
        assertThat(registry.naming().sliceBranchPattern()).isEqualTo("forgelight/slice/{key}");
        assertThat(registry.naming().commitRefTrailer()).isEqualTo("REF: {key}");

        // jira workflow mapping
        assertThat(registry.jiraWorkflow().stateFor("done")).isEqualTo("Done");
        assertThat(registry.jiraWorkflow().stateFor("in-review")).isEqualTo("In Review");
    }

    @Test
    void registryIsImmutable() {
        Registry registry = loader.load(read("valid-full.yaml"), "valid-full.yaml");
        assertThatThrownBy(() -> registry.repos().add(null))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> registry.modelRouting().byRole().put(RepoRole.SERVICE, "x"))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> registry.jiraWorkflow().states().put("a", "b"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    // ---- valid: naming defaults to ADR-0019 ---------------------------------

    @Test
    void namingDefaultsToAdr0019WhenAbsent() {
        Registry registry = loader.load(read("valid-minimal.yaml"), "valid-minimal.yaml");

        assertThat(registry.naming().storyBranchPattern()).isEqualTo("forgelight/story/{key}");
        assertThat(registry.naming().sliceBranchPattern()).isEqualTo("forgelight/slice/{key}");
        assertThat(registry.naming().commitRefTrailer()).isEqualTo("REF: {key}");

        // soft threshold defaults to 0.8 when unspecified
        assertThat(registry.costCeiling().softThresholdPct())
                .isEqualTo(CostCeiling.DEFAULT_SOFT_THRESHOLD_PCT);
        // optional sections default empty
        assertThat(registry.environments()).isEmpty();
        assertThat(registry.jiraWorkflow().states()).isEmpty();
    }

    // ---- invalid: unknown role ----------------------------------------------

    @Test
    void unknownRoleIsLocationAwareAndNamesTheRole() {
        InvalidRegistryException ex = loadExpectingError("invalid-unknown-role.yaml");

        assertThat(ex.getMessage())
                .contains("unknown repo role 'backend'")
                .contains("[service, client, contracts, qa-automation, knowledge]");
        // the role value is on line 4 of the fixture
        assertThat(ex.hasLocation()).isTrue();
        assertThat(ex.line()).contains(4);
        assertThat(ex.getMessage()).contains(":4:");
    }

    // ---- invalid: missing required repo field -------------------------------

    @Test
    void missingRequiredRepoFieldIsLocationAware() {
        InvalidRegistryException ex = loadExpectingError("invalid-missing-repo-field.yaml");

        assertThat(ex.getMessage())
                .contains("repo 'the-service'")
                .contains("missing required field 'check'");
        assertThat(ex.hasLocation()).isTrue();
    }

    // ---- invalid: malformed YAML --------------------------------------------

    @Test
    void malformedYamlIsLocationAwareNotGeneric() {
        InvalidRegistryException ex = loadExpectingError("invalid-malformed.yaml");

        assertThat(ex.getMessage()).contains("malformed YAML");
        assertThat(ex.hasLocation()).isTrue();
        assertThat(ex.line()).isPresent();
    }

    // ---- invalid: missing top-level section ---------------------------------

    @Test
    void missingReposSectionFailsFast() {
        String yaml = """
                concurrency:
                  global: 1
                  per-story: 1
                cost-ceiling:
                  per-story-usd: 5
                models:
                  default: m
                """;
        assertThatThrownBy(() -> loader.load(yaml, "no-repos.yaml"))
                .isInstanceOf(InvalidRegistryException.class)
                .hasMessageContaining("missing required section 'repos'");
    }

    @Test
    void nonPositiveConcurrencyIsRejected() {
        String yaml = """
                repos:
                  s:
                    remote: r
                    role: service
                    check: c
                concurrency:
                  global: 0
                  per-story: 1
                cost-ceiling:
                  per-story-usd: 5
                models:
                  default: m
                """;
        assertThatThrownBy(() -> loader.load(yaml, "bad-concurrency.yaml"))
                .isInstanceOf(InvalidRegistryException.class)
                .hasMessageContaining("concurrency.global must be greater than 0");
    }

    // ---- file-path loading + location format --------------------------------

    @Test
    void loadsFromFileAndPathAppearsInError(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("forgelight.yaml");
        Files.writeString(file, read("invalid-unknown-role.yaml"));

        assertThatThrownBy(() -> loader.load(file))
                .isInstanceOf(InvalidRegistryException.class)
                .hasMessageContaining(file.toString())
                .hasMessageContaining("unknown repo role 'backend'");
    }

    // ---- helpers ------------------------------------------------------------

    private InvalidRegistryException loadExpectingError(String fixture) {
        try {
            loader.load(read(fixture), fixture);
        } catch (InvalidRegistryException e) {
            return e;
        }
        throw new AssertionError("expected " + fixture + " to fail validation, but it loaded");
    }

    private static String read(String fixture) {
        String resource = "/registry/" + fixture;
        try (InputStream in = RegistryLoaderTest.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("missing test fixture: " + resource);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
