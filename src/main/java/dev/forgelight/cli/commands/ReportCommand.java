package dev.forgelight.cli.commands;

import dev.forgelight.cli.M0;
import org.springframework.shell.core.command.annotation.Command;
import org.springframework.stereotype.Component;

/**
 * {@code forgelight report} — projects the event log into a value-ledger and
 * autonomy report.
 *
 * <p>Stubbed in slice 01; real behavior arrives in M4.
 */
@Component
public class ReportCommand {

    @Command(name = "report", group = "ForgeLight",
            description = "Project the event log into a value-ledger and autonomy report.")
    public String report() {
        return M0.notYetImplemented("report");
    }
}
