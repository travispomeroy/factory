package dev.forgelight.cli.commands;

import dev.forgelight.cli.M0;
import org.springframework.shell.core.command.annotation.Command;
import org.springframework.stereotype.Component;

/**
 * {@code forgelight approve} — delivers a human gate decision
 * ({@code approve} / {@code reject} / {@code revise}) to a parked gate.
 *
 * <p>Stubbed in slice 01; real behavior arrives in M1 (terminal channel).
 */
@Component
public class ApproveCommand {

    @Command(name = "approve", group = "ForgeLight",
            description = "Deliver a gate decision (approve / reject / revise) to a parked gate.")
    public String approve() {
        return M0.notYetImplemented("approve");
    }
}
