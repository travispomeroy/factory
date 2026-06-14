# Tournament mode is orthogonal to HITL (different risk types, stackable)

Resolves #19. Tournament and HITL both handle "risky" slices but address
**different kinds of risk**, so they have different triggers and can co-apply.

## Different risk types

- **HITL handles sensitivity / accountability risk** — auth, payments,
  destructive ops, migrations. You want a **human accountable**; an AI picking
  among AI attempts is not a substitute. → HITL tagging
  ([[0027-afk-hitl-tagging-owned-by-to-issues]]).
- **Tournament handles difficulty / uncertainty risk** — tricky algorithm,
  ambiguous design with many valid approaches, high first-shot variance. The
  problem is variance, not accountability; N candidates + pick-best raises quality
  through diversity, **no human needed**.

They **stack**: a slice can be both best-of-3 (tournament improves the candidate)
and HITL (human reviews the winner). Routing them as one trigger would force a
false either/or.

## v1 decisions

- **Pick-a-winner, not synthesize.** The judge scores N candidates against
  acceptance criteria and picks one. Synthesis (merging best parts) is a harder,
  less-trustworthy later capability.
- **Pipeline placement.** N implementations in N worktrees (nearly free given the
  worktree machinery, §15) → judge picks the winner → the winner enters the
  normal `implement→checks→critic→merge` flow (plus the HITL checkpoint if also
  tagged). The tournament **judge** (comparative: "which is best") is a pre-step;
  the **critic** (absolute: "good enough to merge") still gates
  ([[0011-critic-review-mechanics-and-budget]]). Distinct roles, even if the same
  model.
- **Trigger:** planner-flagged (difficulty/uncertainty) + manual override.
- **Cost & autonomy:** a deliberate per-slice cost-vs-quality spend
  (`strategy: best-of-3`), using per-role model routing (N cheap implementers +
  1 frontier judge, or the inverse). It is an **internal strategy, not a
  touchpoint** — no autonomy-score impact (no human unless also HITL); it shows
  up as a cost line, not an escalation.
