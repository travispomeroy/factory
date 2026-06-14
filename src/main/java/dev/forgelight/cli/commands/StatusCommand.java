package dev.forgelight.cli.commands;

import dev.forgelight.cli.M0;
import org.springframework.shell.core.command.annotation.Command;
import org.springframework.stereotype.Component;

/**
 * {@code forgelight status} — reads the store and lists known stories, their
 * phase, and any parked gates.
 *
 * <p>Stubbed in slice 01; the real implementation arrives in M0 slice 11.
 */
@Component
public class StatusCommand {

    @Command(name = "status", group = "ForgeLight",
            description = "List known stories, their phase, and any parked gates.")
    public String status() {
        return M0.notYetImplemented("status");
    }
}
