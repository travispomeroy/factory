# HITL human-owned mode mechanics

## Where the human authors

v1 is single-player on the human's machine, so the provisioned workspace *is*
local. ForgeLight cuts the slice branch, creates the worktrees, assigns the
subtask, and the human **edits in those provisioned worktrees directly**.
human-owned = "the factory sets up branches and worktrees; you write the diff in
them; you signal when done." Not an abstract assign-and-wait where the human
works elsewhere and ForgeLight reconciles.

## Gate posture and completion signal

A human authoring a slice is not approving anything, so the broker's
`approve | reject | revise` decisions do not fit. human-owned parks at a distinct
posture — **`awaiting-human-authorship`**, not `awaiting-approval` — whose
resolution is a **completion signal** (`forgelight submit <SLICE-KEY>` / a
`submitted` resolution), reusing the broker machinery rather than a parallel path.

## The human's diff gets author-agnostic treatment

Once submitted, the slice re-enters normal flow unchanged:

- The critic agent reviews it, the registry's automated checks run, and it is
  subject to the review budget — exactly as for an agent diff (§3.2: review
  "applies regardless of who authored the diff").
- The `commit-msg` hook ([[0005-agentrunner-drives-claude-cli]]) applies to the
  human too — `type(scope): description` with a `REF: <STORY-KEY>` trailer
  ([[0019-branch-and-commit-naming-policy]]) is enforced uniformly.
- If the critic **rejects**, `revise` routes back **to the human** (not an agent
  implementer) with the critic's feedback: the revise loop is human→critic→human.
  A human can be told by the AI critic that their diff misses the acceptance
  criteria, with reasons.

## Autonomy

human-owned is a **planned** touchpoint, so it does **not** affect the autonomy
score ([[0012-autonomy-score-blunt-boundary-story-level]]); the human's time
counts only in the *attention* metric ("time in HITL slices"). A story full of
human-owned slices can still ship green.
