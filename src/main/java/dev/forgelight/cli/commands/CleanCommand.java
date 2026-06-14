package dev.forgelight.cli.commands;

import dev.forgelight.cli.M0;
import org.springframework.shell.core.command.annotation.Command;
import org.springframework.stereotype.Component;

/**
 * {@code forgelight clean} — shows what stale workspaces and worktrees it would
 * prune and acts on confirmation.
 *
 * <p>Stubbed in slice 01; the real implementation arrives in M0 (workspace
 * manager, slices 07/08).
 */
@Component
public class CleanCommand {

    @Command(name = "clean", group = "ForgeLight",
            description = "Prune stale workspaces and worktrees left by crashed runs.")
    public String clean() {
        return M0.notYetImplemented("clean");
    }
}
