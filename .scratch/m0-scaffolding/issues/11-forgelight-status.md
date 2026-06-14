# 11 — `forgelight status`

Status: ready-for-agent
Type: AFK

## Parent

`.scratch/m0-scaffolding/PRD.md`

## What to build

`forgelight status` reads the store and lists known stories with their current
phase and any parked gates. Run outside an initialized `.forgelight/` project, it
exits non-zero with a readable error (no stack trace).

## Acceptance criteria

- [ ] `forgelight status` lists stories with their phase and any awaiting gates.
- [ ] Run outside an initialized project, it exits non-zero with a clear error and no stack trace.
- [ ] Tests drive `status` via the CLI test API against a seeded temp store.

## Blocked by

- `04-event-log-write-ahead-intent`
- `05-forgelight-init`
