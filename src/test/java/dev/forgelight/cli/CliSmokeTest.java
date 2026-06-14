package dev.forgelight.cli;

import dev.forgelight.ForgelightApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.shell.test.ShellScreen;
import org.springframework.shell.test.ShellTestClient;
import org.springframework.shell.test.autoconfigure.ShellTest;
import org.springframework.test.context.ContextConfiguration;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.springframework.shell.test.ShellAssertions.assertThat;

/**
 * Smoke test for the M0 CLI surface, driven through Spring Shell's programmatic
 * test API (issue 01 acceptance: "exercises --help via the test API", and
 * "lists all M0 commands with one-line descriptions").
 */
@ShellTest
@ContextConfiguration(classes = ForgelightApplication.class)
class CliSmokeTest {

    /**
     * The full M0 command surface, each mapped to a distinctive word from its
     * registered description. The command name proves the command is registered;
     * the description word proves {@code help} renders the one-line description
     * (issue 01 criterion 2), not just the name. A single distinctive word is used
     * deliberately: it cannot be split across a terminal wrap the way a multi-word
     * phrase can, and each word appears only in its own command's description.
     */
    private static final Map<String, String> M0_COMMANDS = new LinkedHashMap<>();

    static {
        M0_COMMANDS.put("init", "Scaffold");          // Scaffold a .forgelight/ project...
        M0_COMMANDS.put("status", "parked");          // ...any parked gates.
        M0_COMMANDS.put("watch", "Live-follow");      // Live-follow a running story's...
        M0_COMMANDS.put("logs", "output");            // ...event log and run output...
        M0_COMMANDS.put("approve", "revise");         // approve / reject / revise...
        M0_COMMANDS.put("resume", "reconciliation");  // crash-recovery reconciliation...
        M0_COMMANDS.put("verify", "defects");         // ...and file defects.
        M0_COMMANDS.put("report", "autonomy");        // ...value-ledger and autonomy report.
        M0_COMMANDS.put("show-prompt", "artifact");   // ...fully-resolved prompt artifact...
        M0_COMMANDS.put("clean", "Prune");            // Prune stale workspaces...
        M0_COMMANDS.put("forge", "lifecycle");        // ...the full factory lifecycle.
    }

    @Autowired
    ShellTestClient client;

    @Test
    void helpListsAllM0Commands() throws Exception {
        ShellScreen screen = client.sendCommand("help");

        for (String command : M0_COMMANDS.keySet()) {
            assertThat(screen).containsText(command);
        }
    }

    @Test
    void helpShowsOneLineDescriptionsNotJustNames() throws Exception {
        ShellScreen screen = client.sendCommand("help");

        for (Map.Entry<String, String> entry : M0_COMMANDS.entrySet()) {
            // The distinctive word from each command's description must render,
            // proving help lists descriptions alongside the bare command names.
            assertThat(screen).containsText(entry.getValue());
        }
    }

    @Test
    void unimplementedCommandReturnsClearMessageNotStackTrace() throws Exception {
        ShellScreen screen = client.sendCommand("init");

        assertThat(screen).containsText("not yet implemented in M0");
    }
}
