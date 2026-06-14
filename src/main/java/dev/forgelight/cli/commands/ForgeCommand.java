package dev.forgelight.cli.commands;

import dev.forgelight.cli.M0;
import org.springframework.shell.core.command.annotation.Command;
import org.springframework.stereotype.Component;

/**
 * {@code forgelight forge <STORY-KEY>} — hands a story to the factory and drives
 * it through the full plan → implement → review → publish → verify lifecycle.
 * This is ForgeLight's primary entry point (the "forge" in the forge metaphor).
 *
 * <p>Named {@code forge} rather than {@code run} to avoid colliding with the
 * domain term <em>Run</em> (one agent invocation); see the CLAUDE.md glossary.
 *
 * <p>Stubbed in slice 01; real behavior arrives in M1.
 */
@Component
public class ForgeCommand {

    @Command(name = "forge", group = "ForgeLight",
            description = "Forge a story (Jira key): drive it through the full factory lifecycle.")
    public String forge() {
        return M0.notYetImplemented("forge");
    }
}
