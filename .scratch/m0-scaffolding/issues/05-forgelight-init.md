# 05 — `forgelight init`

Status: ready-for-agent
Type: AFK

## Parent

`.scratch/m0-scaffolding/PRD.md`

## What to build

`forgelight init` scaffolds a project in the current directory: it creates
`.forgelight/`, applies the store schema (all migrations present, including the
event log), and writes a commented starter `forgelight.yaml`. It is idempotent and
refuses to clobber an existing `.forgelight/`.

## Acceptance criteria

- [ ] `forgelight init` creates `.forgelight/` with an initialized SQLite store at the full current schema.
- [ ] A commented starter `forgelight.yaml` is written.
- [ ] Re-running `init` on an initialized project refuses to clobber and exits with a clear message and non-zero code.
- [ ] An `init` event is recorded in the event log.
- [ ] Tests drive `init` via the CLI test API and assert the created artifacts and idempotency.

## Blocked by

- `02-config-registry-loading`
- `03-sqlite-store-foundation`
- `04-event-log-write-ahead-intent`
