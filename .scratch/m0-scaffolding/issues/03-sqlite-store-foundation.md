# 03 — SQLite store foundation + migrations

Status: ready-for-agent
Type: AFK

## Parent

`.scratch/m0-scaffolding/PRD.md`

## What to build

The SQLite execution-state store under `.forgelight/`, accessed via JDBC, with
versioned schema migrations. Defines the core entity tables — **stories**, **runs**
(including a column for the stored fully-resolved prompt artifact), **gates**,
**workspaces**/**worktrees**, and **phase transitions** — and a store API to
create and read those entities. This store records *execution state only*; Jira
remains the system of record for the plan.

## Acceptance criteria

- [ ] Opening or creating the store applies all pending migrations to a single-file SQLite database.
- [ ] Core entity tables exist: stories, runs (with a prompt-artifact column), gates, workspaces, worktrees, phase_transitions.
- [ ] The store API round-trips each entity against a temporary database.
- [ ] Migrations are versioned and idempotent — applying them twice is a no-op.
- [ ] Tests exercise the store API against a real temp SQLite file.

## Blocked by

- `01-project-skeleton`
