# 01 — Project skeleton: Maven + Spring Shell, `forgelight --help`

Status: ready-for-agent
Type: AFK

## Parent

`.scratch/m0-scaffolding/PRD.md`

## What to build

A runnable Maven project (Java 25) using Spring Shell that produces a `forgelight`
command. `forgelight --help` lists the full M0 command surface. Every M0 command
name is registered — `init`, `status`, `watch`, `logs`, `approve`, `resume`,
`verify`, `report`, `show-prompt`, `clean`, `run` — and any command not yet
implemented responds with a clear "not yet implemented in M0" message rather than
a stack trace. This slice establishes the build, the application bootstrap, and
the CLI substrate every other M0 slice builds into. Maven is the build tool;
Java 25 is the language level; Spring Shell drives the command surface.

## Acceptance criteria

- [ ] A clean checkout builds and runs its tests via a single Maven command.
- [ ] `forgelight --help` (and bare invocation) lists all M0 commands with one-line descriptions.
- [ ] Not-yet-implemented commands return a clear "not yet implemented in M0" message, never a stack trace.
- [ ] Java 25 is the configured language level and Spring Shell provides the command surface.
- [ ] A smoke test exercises `--help` via Spring Shell's programmatic test API.

## Blocked by

None - can start immediately.
