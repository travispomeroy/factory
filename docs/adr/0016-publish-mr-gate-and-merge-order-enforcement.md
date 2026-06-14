# Publish: MR is the gate, never merge to main, merge-order as an Scm-seam guarantee

## Squash vs. preserve (resolves #2)

Per-repo config, **default preserve**. Preserve keeps each slice's individual
commits in main's history (each carrying a `REF: <STORY-KEY>` trailer per
[[0019-branch-and-commit-naming-policy]]) — full commit-level history, with
slice-level traceability via the slice branch name `forgelight/slice/<SLICE-KEY>`
that Jira surfaces on the subtask. Squash (one collapsed commit per slice, losing
intra-slice granularity) is the per-repo opt-in. Easily reversible per repo.

## ForgeLight never merges to main

Publish raises MRs and **stops**. The human's existing GitLab review-and-merge
ritual *is* the gate — there is no separate ForgeLight approval gate in publish.
The factory's write authority ends at "MR raised." The story transitions to
terminal when the last **feature** MR is merged **by a human**, observed by
polling (§6). This boundary is load-bearing for the trust model and for
attention accounting (MR review is counted human time,
[[0013-attention-is-absolute-cycle-time-is-the-baseline]]).

## Out-of-order merge protection is an Scm-seam guarantee

The `Scm` interface guarantees "a dependent MR cannot be merged before its
prerequisite." Each implementation satisfies it by the best means available:

- **GitLab Premium/Ultimate (enterprise default):** native cross-project
  **merge-request dependencies** (`POST /projects/:id/merge_requests/:iid/blocks`).
  Verified against GitLab 18.4 docs: the feature is Premium/Ultimate only —
  *"merge requests from GitLab Free projects cannot depend on other merge
  requests"* — but **cross-project dependencies are supported**, which is exactly
  what contracts-first needs (contracts-repo MR blocks service-repo MR). For the
  enterprise target this is the primary physical block.
- **Portable fallback (GitLab CE/Free, and future GitHub/Bitbucket backends):** a
  ForgeLight-added **CI check** on the dependent MR that fails while the
  prerequisite MR is unmerged. This is the SCM-agnostic enforcement — GitHub has
  no native cross-PR dependency primitive — so it keeps contracts-first
  physically enforceable regardless of platform.

The MR descriptions always state merge order ("merge order 2 of 4 — after
`platform-protos!47`") and cross-link siblings, on every tier.
