# Gate broker concurrency: atomic first-writer-wins, immutable first decision

"Whichever answers first wins" (§7) is a race live from **M1**: the terminal
channel's attached and detached modes are two racers on every gate (an
interactive session vs. `forgelight approve … --gate …` from another shell). The
broker needs a real concurrency model now.

## Model

- **Atomic first-writer-wins CAS.** The gate sits in `awaiting-approval`. The
  first `submitDecision` atomically transitions it to `decided` (recording
  decision + actor + timestamp) via a conditional SQLite update
  (`UPDATE … WHERE state = 'awaiting'`). A later decision finds the gate no
  longer awaiting → **no-op returning "already decided by <actor> at <time>"** to
  the late submitter. The loser gets a clear message, never silent drop or
  double-apply.
- **Exactly-once unpark.** The orchestrator unparks off the atomic
  awaiting→decided transition, so a racing/duplicate submission cannot
  double-unpark. The CAS is the exactly-once boundary.
- **Durable, resume-processed decisions.** `forgelight approve` writes the
  decision to the gate record even with no orchestrator running; on
  `forgelight resume` the orchestrator observes the gate is `decided` and
  proceeds ([[0006-resumability-and-crash-recovery]]). Channels accept decisions
  independently of orchestrator liveness.
- **Idempotent submission.** A retried decision is a harmless "already decided"
  no-op (or deduped by decision id), so at-least-once channel delivery is safe.

## The first decision is immutable

A human who loses the race is told who won and exits; a later decision **never
overrides** an earlier one. Override windows (e.g. a senior overriding a junior)
were rejected: they would undermine the audit trail and the append-only event
log. If an org ever requires overrides, it must be revisited as its own ADR.
