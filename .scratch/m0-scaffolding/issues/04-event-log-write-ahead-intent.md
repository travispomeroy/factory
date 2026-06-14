# 04 — Append-only event log + write-ahead intent

Status: ready-for-agent
Type: AFK

## Parent

`.scratch/m0-scaffolding/PRD.md`

## What to build

The append-only **event log** in the same store, complete from day one. Define the
full enumeration of event types the system will ever emit — phase transition; gate
open/close/decision; run start/stop; merge intent/commit; escalation; MR action;
plus M0's own (init, workspace create/prune). Each event carries a timestamp,
actor (agent/human/system), optional cost, and a `planned | unplanned` tag on
human touchpoints. Provide a **write-ahead intent** API (emit an intent event
before a side effect, a completion event after) and projection reads. The log is
strictly append-only and monotonically ordered.

## Acceptance criteria

- [ ] The complete event-type enumeration is defined, even though M0 emits only a subset.
- [ ] Events carry timestamp, actor, optional cost, and `planned | unplanned` where applicable.
- [ ] The write-ahead intent API records an intent event and then a matching completion event.
- [ ] Append-only is enforced: updating or deleting an event fails; ordering is monotonic.
- [ ] Projection reads return a story's events in order.
- [ ] Tests assert append-only enforcement, ordering, and intent→completion pairing against a temp DB.

## Blocked by

- `03-sqlite-store-foundation`
