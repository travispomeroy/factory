package dev.forgelight.cli.commands;

import dev.forgelight.cli.M0;
import org.springframework.shell.core.command.annotation.Command;
import org.springframework.stereotype.Component;

/**
 * {@code forgelight show-prompt} — prints the fully-resolved prompt artifact
 * stored for a run.
 *
 * <p>Stubbed in slice 01; real behavior arrives in M1/M2.
 */
@Component
public class ShowPromptCommand {

    @Command(name = "show-prompt", group = "ForgeLight",
            description = "Print the fully-resolved prompt artifact stored for a run.")
    public String showPrompt() {
        return M0.notYetImplemented("show-prompt");
    }
}
