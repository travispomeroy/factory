package dev.forgelight.cli.commands;

import dev.forgelight.cli.M0;
import org.springframework.shell.core.command.annotation.Command;
import org.springframework.stereotype.Component;

/**
 * {@code forgelight init} — scaffolds a project: a {@code .forgelight/}
 * directory, the SQLite store, and a starter {@code forgelight.yaml}.
 *
 * <p>Stubbed in slice 01; the real implementation arrives in M0 slice 05.
 */
@Component
public class InitCommand {

    @Command(name = "init", group = "ForgeLight",
            description = "Scaffold a .forgelight/ project: SQLite store + starter forgelight.yaml.")
    public String init() {
        return M0.notYetImplemented("init");
    }
}
