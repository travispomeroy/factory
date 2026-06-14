package dev.forgelight.cli.commands;

import dev.forgelight.cli.M0;
import org.springframework.shell.core.command.annotation.Command;
import org.springframework.stereotype.Component;

/**
 * {@code forgelight logs} — shows the event log and run output for a story.
 *
 * <p>Stubbed in slice 01; real behavior arrives in M1+.
 */
@Component
public class LogsCommand {

    @Command(name = "logs", group = "ForgeLight",
            description = "Show the event log and run output for a story.")
    public String logs() {
        return M0.notYetImplemented("logs");
    }
}
