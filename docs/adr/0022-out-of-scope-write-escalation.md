# Out-of-scope-write escalation mechanics (resolves #10)

When an agent legitimately needs an undeclared repo, the escalation composes with
ADR-0005 (stateless allowlist hook), ADR-0001 (Jira annotations), ADR-0006
(checkpoint resume), and ADR-0012 (autonomy).

## Detect at the run boundary, do not abort mid-run

The `PreToolUse` hook denies the write to the undeclared repo and drops a marker
([[0005-agentrunner-drives-claude-cli]]). The run is **not** aborted: the denied
call returns "denied," the agent finishes what it can in-scope, and the run ends
naturally. The orchestrator sees the marker at the run boundary and **converts
the next verify-and-continue iteration into the out-of-scope gate** instead of
re-invoking. This preserves legitimate in-scope work (no hard reset of good work)
and keeps scope held (the bad write never happened).

## On approve — four-part atomic expansion

1. Add a **worktree** for the approved repo to the workspace on the slice branch
   (cutting that repo's story branch on demand if the repo was wholly out of
   scope, per §3.1).
2. **Update the slice's `repos-touched` annotation in Jira** — required by the
   rehydration invariant ([[0001-jira-plan-storage-without-custom-fields]]); a
   teammate rehydrating must see the expanded scope.
3. **Update the stateless allowlist** (`.forgelight/slice.json`) so the hook now
   permits the repo.
4. **Resume with a fresh run** from the checkpoint
   ([[0006-resumability-and-crash-recovery]]), the agent now seeing the new
   worktree and expanded context.

## On reject

Route back to the implementer with revise feedback ("that repo is out of scope;
solve within your declared repos"). If it persistently re-hits the wall, the
slice was genuinely mis-scoped → escalate to the planner for re-decomposition
rather than loop.

## Autonomy + decomposition signal

An out-of-scope write is an **unplanned escalation → amber**
([[0012-autonomy-score-blunt-boundary-story-level]]), even when approved and
benign — it was a genuine surprise, so it is *not* reclassified as planned once
approved. It is also a **decomposition-quality signal**: repeated out-of-scope
approvals in a repo mean the planner systematically under-scopes that domain — a
recurring cause the retro step ([[0021-retro-step-high-precision]]) should
eventually surface.
