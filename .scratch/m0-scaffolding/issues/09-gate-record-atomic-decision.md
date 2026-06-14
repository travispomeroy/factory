# 09 — Gate record + atomic decision transition

Status: ready-for-agent
Type: AFK

## Parent

`.scratch/m0-scaffolding/PRD.md`

## What to build

The durable **gate** record and its atomic decision transition (ADR-0023). A gate
sits in `awaiting-approval`; the first `submitDecision` atomically transitions it
to `decided` (recording decision, actor, timestamp) via a conditional update. A
second decision finds the gate no longer awaiting and is a no-op returning
"already decided by `<actor>` at `<time>`". The first decision is immutable.
Decisions are durable — recordable with no orchestrator process running — and
consumed on resume.

## Acceptance criteria

- [ ] A gate record persists with state `awaiting-approval`.
- [ ] The first decision atomically transitions `awaiting → decided` and records decision + actor + timestamp.
- [ ] A racing or duplicate decision is a no-op reporting who already decided; the first decision is never overwritten.
- [ ] A decision can be written with no orchestrator process running and observed later.
- [ ] A concurrency test fires two simultaneous decisions and asserts exactly one wins.

## Blocked by

- `04-event-log-write-ahead-intent`
