# 10 — Per-story phase-state-machine skeleton

Status: ready-for-agent
Type: AFK

## Parent

`.scratch/m0-scaffolding/PRD.md`

## What to build

A per-story **phase** state machine skeleton, store-backed and resumable. Phases
are a **configurable lifecycle list** (plan, implement, review, publish, verify)
rather than hardcoded control flow (§11), so event-triggered and future phases
slot in. The machine records phase transitions to the store and event log and can
resume from the last recorded phase. No phase does real work yet — this is the
skeleton the later milestones fill in.

## Acceptance criteria

- [ ] The phase lifecycle is defined as configurable data, not hardcoded control flow.
- [ ] Advancing a story records a phase transition in the store and an event in the log.
- [ ] After a simulated restart, the machine resumes from the last recorded phase.
- [ ] Tests assert transition recording and resume-from-last-phase.

## Blocked by

- `04-event-log-write-ahead-intent`
