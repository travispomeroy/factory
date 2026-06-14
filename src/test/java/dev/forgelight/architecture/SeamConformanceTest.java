package dev.forgelight.architecture;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Design-conformance rules enforced with ArchUnit (ADR-0030). The headline M0
 * rule: <b>no code outside the wiring layer may import a concrete adapter
 * class</b> — the CLAUDE.md "all seams are interfaces with exactly one v1
 * implementation; no code should import concrete adapter classes directly"
 * invariant, which is what keeps a second implementation slottable (ADR-0024).
 *
 * <p>A "concrete adapter" is a class living in an implementation subpackage
 * (Jira, GitLab, Confluence, the terminal channel, the local executor, the Claude
 * backend, the git-native knowledge store). The "wiring layer" is Spring
 * configuration (the {@code @Configuration} beans that pick the v1 impl). Until a
 * dedicated wiring package exists, Spring {@code @Configuration} classes are the
 * sole exemption.
 */
class SeamConformanceTest {

    /** Production classes only — tests legitimately construct concrete stubs. */
    private static final JavaClasses PRODUCTION = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("dev.forgelight");

    /** A class that lives in a concrete-adapter implementation subpackage. */
    private static final DescribedPredicate<JavaClass> CONCRETE_ADAPTERS =
            JavaClass.Predicates.resideInAnyPackage(
                    "..adapters.tracker.jira..",
                    "..adapters.scm.gitlab..",
                    "..adapters.docs.confluence..",
                    "..adapters.knowledge.git..",
                    "..gates.channels..",
                    "..executor.local..",
                    "..agent.claude.."
            ).as("concrete adapter implementations");

    /** The only code permitted to name a concrete adapter: Spring wiring. */
    private static final DescribedPredicate<JavaClass> WIRING_LAYER =
            JavaClass.Predicates.resideInAnyPackage("..config..")
                    .or(DescribedPredicate.describe(
                            "is annotated with @Configuration",
                            c -> c.isAnnotatedWith("org.springframework.context.annotation.Configuration")))
                    .as("the wiring layer");

    @Test
    void noNonWiringCodeImportsAConcreteAdapter() {
        ArchRule rule = noClasses()
                .that(DescribedPredicate.not(CONCRETE_ADAPTERS))
                .and(DescribedPredicate.not(WIRING_LAYER))
                .should().dependOnClassesThat(CONCRETE_ADAPTERS)
                .as("no code outside the wiring layer imports a concrete adapter class")
                .because("seams are interfaces with exactly one swappable v1 impl (ADR-0024)");

        rule.check(PRODUCTION);
    }

    /**
     * Tripwire (ADR-0030): proves the rule above is not vacuous. The M0 concrete
     * adapters it guards (the Jira + GitLab stubs) must actually be matched by the
     * predicate; if the predicate matched nothing the rule would be a false green.
     * (Most other impl packages are still empty in M0 — their real impls arrive in
     * later milestones — so we assert the two that exist now, not that every
     * guarded package is populated.)
     */
    @Test
    void theGuardedConcreteAdaptersActuallyExist() {
        long matched = PRODUCTION.stream()
                .filter(c -> !c.getSimpleName().equals("package-info"))
                .filter(CONCRETE_ADAPTERS)
                .count();

        assertThat(matched)
                .as("the conformance predicate must match the existing M0 concrete adapters")
                .isGreaterThanOrEqualTo(2);
        assertThat(PRODUCTION.stream().filter(CONCRETE_ADAPTERS).map(JavaClass::getSimpleName))
                .contains("JiraTrackerStub", "GitLabScmStub");
    }

    /**
     * Tripwire (ADR-0030): proves the rule genuinely fires. Feed it a fixture
     * package whose class imports a concrete adapter from outside the wiring
     * layer; the rule must reject it.
     */
    @Test
    void theRuleRejectsANonWiringConcreteImport() {
        JavaClasses fixture = new ClassFileImporter()
                .importPackages("dev.forgelight.architecture.fixture");

        ArchRule rule = noClasses()
                .that(DescribedPredicate.not(CONCRETE_ADAPTERS))
                .and(DescribedPredicate.not(WIRING_LAYER))
                .should().dependOnClassesThat(CONCRETE_ADAPTERS);

        assertThatThrownBy(() -> rule.check(fixture))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("JiraTrackerStub");
    }

    @Test
    void productionImportContainsClassesToCheck() {
        // Sanity: the importer found production classes (not an empty scan).
        assertThat(PRODUCTION).isNotEmpty();
    }
}
