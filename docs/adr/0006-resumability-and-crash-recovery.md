# Resumability and crash recovery

`forgelight resume` is **reconcilable by observation**, not replayable from the
DB. SQLite records *intent and progress*; the filesystem, git, Jira, and GitLab
are the systems of truth for their own domains. Two mechanisms:

## 1. Write-ahead intent in the event log

Every side-effecting step emits an **intent event before** the action and a
**completion event after** (`merge-intent` → `git merge` → `merge-committed`).
On resume, any intent with no matching completion is a *suspect step*: the
orchestrator observes actual state to decide what happened, never assumes. This
is why the append-only log must be complete from day one — it is a recovery
tool, not just an audit trail.

## 2. Reconcile-by-observation, per domain

- **Worktrees:** `git worktree list` is truth. Prune orphans, recreate missing,
  `git worktree prune` stale admin entries.
- **Merges:** ask git (`git merge-base --is-ancestor`) whether the slice branch
  is already merged; record completion if so, redo if not. Never trust a bare
  `merge-intent`.
- **Jira/GitLab:** read current state (subtask status, MR existence) before
  re-issuing, since those calls are not transactional with SQLite.

## 3. Dead mid-run recovery: hard-reset to last checkpoint

A `run-started` with no `run-stopped` is a dead run. Recovery **hard-resets the
slice branch to the last completed-run checkpoint SHA** (recorded in that run's
`run-stopped` event; the slice-branch cut point if no run ever completed), then
re-invokes the agent in a **fresh Claude Code session**.

Chosen over keeping the dead run's committed work because:

- **Agent comprehension:** a fresh run over a clean branch has no ambiguous
  half-finished state to read and reason about; keep-committed risks the agent
  redoing, conflicting with, or building on broken partial work.
- **Token predictability:** a fresh run is predictable; comprehending a partial
  diff adds input tokens + reasoning with high variance. The discarded run's
  compute is already sunk — resetting does not re-charge it.
- **Smaller state space** in the worktree-recovery code (the design's
  self-flagged fiddliest component): every run starts from a known-clean state.

Only the single dead in-flight run's commits are discarded — completed
iterations before it are preserved by the checkpoint. Claude Code `--resume` is
**not** used for crash recovery: resuming an old session against freshly-reset
code would desync agent memory from branch state.
