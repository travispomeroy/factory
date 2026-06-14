package dev.forgelight.adapters.scm;

import java.util.List;
import java.util.Optional;

/**
 * The {@code Scm} seam (GitLab v1): merge requests, MR dependencies (the MR
 * chain), and the deployments/environments API. The factory's responsibility
 * ends at raised MRs (design.md); CI/CD belongs to the customer.
 *
 * <p>M0 ships a stub honoring this contract with no network calls; M1 wires the
 * real GitLab adapter. No code outside the wiring layer may import the concrete
 * adapter (ArchUnit, ADR-0030).
 */
public interface Scm {

    /** Open a merge request; returns the created MR. */
    MergeRequest openMergeRequest(NewMergeRequest request);

    /** Fetch a previously-opened MR by repo + id. */
    Optional<MergeRequest> getMergeRequest(String repo, String mrId);

    /**
     * Declare an MR dependency: {@code dependentMrId} depends on
     * {@code blockingMrId} (the contracts-first MR chain, M3).
     */
    void addMergeRequestDependency(String repo, String dependentMrId, String blockingMrId);

    /** Deployments observed for a repo + environment (verify-phase trigger source). */
    List<Deployment> getDeployments(String repo, String environment);
}
