# 08 — Crash-recovery reconciliation + `clean` / `resume`

Status: ready-for-agent
Type: AFK

## Parent

`.scratch/m0-scaffolding/PRD.md`

## What to build

Crash-recovery reconciliation for workspaces, wired to `forgelight clean` and
`forgelight resume`. **Reconcile by observation**: `git worktree list` is truth —
prune orphan worktrees with no store row, recreate store rows whose worktree is
missing, and clear stale `git worktree` admin entries (ADR-0006). Use the event
log's write-ahead intent to detect **suspect steps** (an intent event without a
matching completion). `forgelight clean` prunes stale workspaces and branches left
by crashed runs, showing what it will do and acting on confirmation;
`forgelight resume` runs reconciliation and reports what it reconciled.

## Acceptance criteria

- [ ] Reconciliation handles all three cases: orphan worktree with no store row; store row with a missing worktree; stale `git worktree` admin entries.
- [ ] An intent event without a matching completion is detected as a suspect step.
- [ ] `forgelight clean` shows pending prunes and acts on confirmation.
- [ ] `forgelight resume` runs reconciliation and reports what it reconciled.
- [ ] Tests simulate crash states against real git temp repos plus the store and assert correct reconciliation.

## Blocked by

- `04-event-log-write-ahead-intent`
- `07-worktree-workspace-manager`
