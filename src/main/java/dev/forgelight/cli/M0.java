package dev.forgelight.cli;

/**
 * Shared CLI helpers for the M0 scaffolding milestone.
 *
 * <p>The full command surface is registered from slice 01, but most commands
 * are filled in by later M0 slices (and by M1+). Until then they return a clear
 * message rather than failing — never a stack trace.
 */
public final class M0 {

    private M0() {
    }

    /**
     * The standard response for a command whose behavior is not yet built.
     *
     * @param command the command name as the operator typed it
     * @return a single-line, stack-trace-free explanation
     */
    public static String notYetImplemented(String command) {
        return "'" + command + "' is not yet implemented in M0.";
    }
}
