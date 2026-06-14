package dev.forgelight.adapters.scm;

import dev.forgelight.adapters.scm.gitlab.GitLabScmStub;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Contract test for the {@code Scm} seam, driving the M0 GitLab stub through the
 * {@link Scm} interface only — no live services.
 */
class ScmContractTest {

    private final GitLabScmStub stub = new GitLabScmStub();
    private final Scm scm = stub;

    @Test
    void opensAndReadsBackAMergeRequest() {
        MergeRequest mr = scm.openMergeRequest(new NewMergeRequest(
                "service",
                "forgelight/slice/PAY-1383",
                "forgelight/story/PAY-1382",
                "Idempotency keys",
                "REF: PAY-1382"));

        assertThat(mr.repo()).isEqualTo("service");
        assertThat(mr.sourceBranch()).isEqualTo("forgelight/slice/PAY-1383");
        assertThat(scm.getMergeRequest("service", mr.id())).contains(mr);
        assertThat(scm.getMergeRequest("service", "!999")).isEmpty();
    }

    @Test
    void recordsMergeRequestDependencies() {
        MergeRequest contracts = scm.openMergeRequest(new NewMergeRequest(
                "contracts", "b1", "main", "Contracts", ""));
        MergeRequest service = scm.openMergeRequest(new NewMergeRequest(
                "service", "b2", "main", "Service", ""));

        scm.addMergeRequestDependency("service", service.id(), contracts.id());

        assertThat(stub.dependenciesOf("service", service.id()))
                .containsExactly(contracts.id());
    }

    @Test
    void deploymentsAreEmptyUntilOneIsObserved() {
        assertThat(scm.getDeployments("service", "dev")).isEmpty();

        stub.seedDeployment(new Deployment("service", "dev", "abc123", "success"));

        assertThat(scm.getDeployments("service", "dev"))
                .extracting(Deployment::ref)
                .containsExactly("abc123");
    }
}
