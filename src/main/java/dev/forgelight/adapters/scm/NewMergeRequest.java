package dev.forgelight.adapters.scm;

/**
 * Request to open a merge request via {@link Scm}.
 *
 * @param repo         the repo (registry repo id) to open the MR in
 * @param sourceBranch the source branch
 * @param targetBranch the target branch
 * @param title        the MR title
 * @param description  the MR description body
 */
public record NewMergeRequest(
        String repo,
        String sourceBranch,
        String targetBranch,
        String title,
        String description) {
}
