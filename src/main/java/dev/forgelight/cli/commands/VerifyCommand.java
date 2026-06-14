package dev.forgelight.cli.commands;

import dev.forgelight.cli.M0;
import org.springframework.shell.core.command.annotation.Command;
import org.springframework.stereotype.Component;

/**
 * {@code forgelight verify} — runs pending tests against a configured
 * environment and files defects.
 *
 * <p>Stubbed in slice 01; real behavior arrives in M5.
 */
@Component
public class VerifyCommand {

    @Command(name = "verify", group = "ForgeLight",
            description = "Run pending tests against a configured environment and file defects.")
    public String verify() {
        return M0.notYetImplemented("verify");
    }
}
