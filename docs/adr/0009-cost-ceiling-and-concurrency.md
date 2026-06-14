# Cost ceiling (graceful hard-stop) and concurrency

## Cost ceiling = a scheduling stop, not a kill

Per-story cost accrues from each run's `total_cost_usd` (parsed from the CLI,
[[0005-agentrunner-drives-claude-cli]]) into the event log. The orchestrator
checks cumulative story cost **before scheduling each new run**:

- `cumulative ≥ ceiling` → **no new runs start**; in-flight runs are **allowed
  to finish** (killing them wastes paid-for spend and leaves dirty worktree
  state to recover). Overshoot of up to one wave's in-flight cost is accepted.
- A **soft threshold** (e.g. 80%) fires a `notify` event first.
- Crossing the ceiling opens an **escalated budget gate**.

In-flight runs finish at their **checkpoints** (one run = one invocation,
[[0006-resumability-and-crash-recovery]]), so a slice may be left at a clean,
deterministic checkpoint but not a finished feature. From the gate the human can:

1. **Raise the ceiling and `resume`** — slices continue from their checkpoints.
2. **Finish by hand** — worktrees are not pruned at the gate, so the human takes
   over the clean checkpoint via the existing `human-owned` HITL mechanism
   (§3.2), then the slice re-enters normal flow including critic review. No new
   machinery needed.

## Concurrency

The real limiter is concurrent `claude` subprocesses (API rate limits + cost
burn), not thread count. A `Semaphore` bounds `concurrency.global`, with a nested
`concurrency.perStory` permit. Virtual threads block cheaply on the semaphore and
on subprocess I/O. 429s get backoff inside the `AgentRunner`, below the
concurrency layer.

## Autonomy score

Budget hard-stop grades **red** (the whole story halts, needs human rescue to
continue), distinct from the milder amber of review-budget exhaustion.
