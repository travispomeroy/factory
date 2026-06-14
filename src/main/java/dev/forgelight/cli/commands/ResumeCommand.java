package dev.forgelight.cli.commands;

import dev.forgelight.cli.M0;
import org.springframework.shell.core.command.annotation.Command;
import org.springframework.stereotype.Component;

/**
 * {@code forgelight resume} — runs crash-recovery reconciliation (ADR-0006) and
 * reports what it reconciled.
 *
 * <p>Stubbed in slice 01; the real implementation arrives in M0 slice 08.
 */
@Component
public class ResumeCommand {

    @Command(name = "resume", group = "ForgeLight",
            description = "Run crash-recovery reconciliation and report what was reconciled.")
    public String resume() {
        return M0.notYetImplemented("resume");
    }
}
