package dev.forgelight;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * ForgeLight entry point: a Spring Shell (Java 25) application that drives the
 * {@code forgelight <command>} surface (ADR-0004).
 *
 * <p>M0 establishes the substrate every later milestone plugs into. The CLI
 * commands live in {@link dev.forgelight.cli.commands}; in this slice they are
 * registered stubs that reply "not yet implemented in M0", and later M0 slices
 * replace them in place with real behavior.
 */
@SpringBootApplication
public class ForgelightApplication {

    public static void main(String[] args) {
        SpringApplication.run(ForgelightApplication.class, helpForBareInvocation(args));
    }

    /**
     * Map a bare invocation and {@code --help}/{@code -h} to the built-in
     * {@code help} command, so {@code forgelight} and {@code forgelight --help}
     * both list the command surface rather than erroring in non-interactive mode.
     */
    static String[] helpForBareInvocation(String[] args) {
        if (args.length == 0) {
            return new String[] {"help"};
        }
        if (args.length == 1 && ("--help".equals(args[0]) || "-h".equals(args[0]))) {
            return new String[] {"help"};
        }
        return args;
    }
}
