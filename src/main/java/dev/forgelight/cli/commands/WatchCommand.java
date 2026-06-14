package dev.forgelight.cli.commands;

import dev.forgelight.cli.M0;
import org.springframework.shell.core.command.annotation.Command;
import org.springframework.stereotype.Component;

/**
 * {@code forgelight watch} — live-follows a running story's phases and gates.
 *
 * <p>Stubbed in slice 01; real behavior arrives in M2.
 */
@Component
public class WatchCommand {

    @Command(name = "watch", group = "ForgeLight",
            description = "Live-follow a running story's phases, runs, and gates.")
    public String watch() {
        return M0.notYetImplemented("watch");
    }
}
