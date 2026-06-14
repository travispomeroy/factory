package dev.forgelight;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the bootstrap arg mapping that backs issue 01's criterion that
 * "{@code forgelight --help} (and bare invocation) lists all M0 commands".
 *
 * <p>This is the honest seam for that behavior: {@link ForgelightApplication#main}
 * runs non-interactively ({@code spring.shell.interactive.enabled=false}), so a
 * bare invocation or a lone {@code --help}/{@code -h} would otherwise error
 * instead of listing commands. {@code helpForBareInvocation} maps those to the
 * built-in {@code help} command, whose output is asserted by {@code CliSmokeTest}.
 */
class ForgelightApplicationTest {

    @Test
    void bareInvocationIsMappedToHelp() {
        assertThat(ForgelightApplication.helpForBareInvocation(new String[] {}))
                .containsExactly("help");
    }

    @Test
    void longHelpFlagIsMappedToHelp() {
        assertThat(ForgelightApplication.helpForBareInvocation(new String[] {"--help"}))
                .containsExactly("help");
    }

    @Test
    void shortHelpFlagIsMappedToHelp() {
        assertThat(ForgelightApplication.helpForBareInvocation(new String[] {"-h"}))
                .containsExactly("help");
    }

    @Test
    void aRealCommandIsPassedThroughUnchanged() {
        String[] args = {"status"};
        assertThat(ForgelightApplication.helpForBareInvocation(args))
                .containsExactly("status");
    }

    @Test
    void aRealCommandWithArgumentsIsPassedThroughUnchanged() {
        String[] args = {"forge", "PAY-1382"};
        assertThat(ForgelightApplication.helpForBareInvocation(args))
                .containsExactly("forge", "PAY-1382");
    }

    @Test
    void helpFlagAmongOtherArgsIsNotTreatedAsBareHelp() {
        // Only a lone --help maps to help; --help passed to a real command is the
        // command's own concern, so it must pass through untouched.
        String[] args = {"status", "--help"};
        assertThat(ForgelightApplication.helpForBareInvocation(args))
                .containsExactly("status", "--help");
    }
}
