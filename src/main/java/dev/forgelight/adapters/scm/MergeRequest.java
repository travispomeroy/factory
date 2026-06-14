package dev.forgelight.adapters.scm;

/**
 * A merge request raised through the {@link Scm} seam.
 *
 * @param id           the SCM-assigned MR id/iid
 * @param repo         the repo (registry repo id) the MR belongs to
 * @param sourceBranch the slice/story branch being merged
 * @param targetBranch the branch being merged into
 * @param webUrl       the MR's web URL (blank for stubs)
 */
public record MergeRequest(
        String id,
        String repo,
        String sourceBranch,
        String targetBranch,
        String webUrl) {
}
