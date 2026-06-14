package dev.forgelight.cli;

import dev.forgelight.ForgelightApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.shell.test.ShellScreen;
import org.springframework.shell.test.ShellTestClient;
import org.springframework.shell.test.autoconfigure.ShellTest;
import org.springframework.test.context.ContextConfiguration;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.springframework.shell.test.ShellAssertions.assertThat;

/**
 * CLI surface for the registry loader: {@code forgelight config validate <path>}
 * driven through Spring Shell's programmatic test client (matching
 * {@code CliSmokeTest}). Asserts a success summary for a valid config and the
 * specific, located error for an invalid one.
 */
@ShellTest
@ContextConfiguration(classes = ForgelightApplication.class)
class ConfigCommandTest {

    @Autowired
    ShellTestClient client;

    @Test
    void validConfigReportsOk(@TempDir Path dir) throws Exception {
        Path file = writeFixture(dir, "valid-full.yaml");

        ShellScreen screen = client.sendCommand("config validate " + file);

        assertThat(screen).containsText("OK");
        assertThat(screen).containsText("3 repo");
    }

    @Test
    void invalidConfigReportsSpecificLocatedError(@TempDir Path dir) throws Exception {
        Path file = writeFixture(dir, "invalid-unknown-role.yaml");

        ShellScreen screen = client.sendCommand("config validate " + file);

        assertThat(screen).containsText("INVALID");
        assertThat(screen).containsText("unknown repo role");
    }

    @Test
    void missingFileReportsClearMessageNotStackTrace(@TempDir Path dir) throws Exception {
        Path missing = dir.resolve("nope.yaml");

        ShellScreen screen = client.sendCommand("config validate " + missing);

        assertThat(screen).containsText("no such file");
    }

    private static Path writeFixture(Path dir, String fixture) throws IOException {
        Path file = dir.resolve(fixture);
        Files.writeString(file, read(fixture));
        return file;
    }

    private static String read(String fixture) {
        String resource = "/registry/" + fixture;
        try (InputStream in = ConfigCommandTest.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("missing test fixture: " + resource);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
