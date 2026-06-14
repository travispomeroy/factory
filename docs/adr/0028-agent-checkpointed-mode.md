# agent-checkpointed HITL mode: two fixed checkpoints, human after the critic

Completes the HITL model (the default mode; `human-owned` is
[[0018-hitl-human-owned-mode]]). Resolves #16.

## The two checkpoints

- **Plan-of-attack — before any code.** The agent proposes its approach (what it
  will change across which repos, the design) and pauses at a planned gate
  *before implementing*. The human approves / rejects / revises. This is the
  cheapest intervention point — redirecting a wrong approach before a line is
  written is where human architectural judgment pays off most, far more than
  reviewing finished code. The high-value half of the mode.
- **Pre-merge — after the critic, before merge.** See ordering below.

## Pre-merge supplements the critic and sits after it

The pre-merge human checkpoint does **not** replace the critic review that gates
every merge (§3.3) — it supplements it, and runs after it:

```
implement → automated checks → critic review (loop until pass or budget)
          → human pre-merge checkpoint → merge to story branch
```

The human **only sees critic-passed slices**, and the gate carries the **critic's
verdict in its reasoning trail** (§10). Critic-first because:

- **Efficiency** — the human never spends attention on a slice the critic would
  have bounced; the AI pre-filters.
- **Better decisions** — the human reviews AI-vetted code with the critic's
  analysis in hand, not a raw diff.

If the critic rejects, it loops to the implementer (review budget,
[[0011-critic-review-mechanics-and-budget]]); the human checkpoint does not fire
until the critic passes.

## Properties

- Both checkpoints are **planned** gates → no autonomy-score impact
  ([[0012-autonomy-score-blunt-boundary-story-level]]); time counts as HITL
  attention.
- The mode is a strict **superset of the AFK flow** (same
  implement→checks→critic→merge pipeline with two human gates inserted), which is
  what makes it cheap to build.
- **Fixed two checkpoints in v1.** Per-slice/per-org checkpoint configurability is
  revisited only if pilots demand it — before-code and before-merge are the two
  highest-leverage moments; more checkpoints is friction without obvious payoff.
