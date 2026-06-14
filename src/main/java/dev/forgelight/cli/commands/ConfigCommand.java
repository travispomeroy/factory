package dev.forgelight.cli.commands;

import dev.forgelight.registry.InvalidRegistryException;
import dev.forgelight.registry.Registry;
import dev.forgelight.registry.RegistryLoader;
import org.springframework.shell.core.command.annotation.Argument;
import org.springframework.shell.core.command.annotation.Command;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * {@code forgelight config validate <path>} — loads and validates a
 * {@code forgelight.yaml} and reports either a one-line success summary or the
 * precise, location-aware validation error.
 *
 * <p>This is the CLI surface for the registry loader (M0 slice 02): the operator
 * gets fail-fast feedback on a config before a run, with the exact line/column
 * of any problem rather than a stack trace.
 */
@Component
public class ConfigCommand {

    private final RegistryLoader loader = new RegistryLoader();

    @Command(name = "config validate", group = "ForgeLight",
            description = "Load and validate a forgelight.yaml; report success or the specific error.")
    public String validate(
            @Argument(index = 0, description = "Path to the forgelight.yaml to validate.")
            String path) {

        if (path == null || path.isBlank()) {
            return "config validate: a path to a forgelight.yaml is required.";
        }
        Path file = Path.of(path);
        if (!Files.exists(file)) {
            return "config validate: no such file: " + path;
        }
        try {
            Registry registry = loader.load(file);
            return "OK: %s — %d repo(s), %d environment(s); concurrency %d/%d, ceiling $%s."
                    .formatted(
                            path,
                            registry.repos().size(),
                            registry.environments().size(),
                            registry.concurrency().global(),
                            registry.concurrency().perStory(),
                            trim(registry.costCeiling().perStoryUsd()));
        } catch (InvalidRegistryException e) {
            return "INVALID: " + e.getMessage();
        }
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
