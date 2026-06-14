# 12 — GraalVM native-image → working `forgelight` native binary

Status: ready-for-agent
Type: AFK

## Parent

`.scratch/m0-scaffolding/PRD.md`

## What to build

A GraalVM native-image build that produces a working `forgelight` native binary
(the M0 capstone). The native binary runs `forgelight --help` and the implemented
M0 commands. Includes the reflection/resource configuration that Spring Shell and
the SQLite JDBC driver require under native-image. Best landed after the CLI
commands exist, so the binary exercises real behavior.

## Acceptance criteria

- [ ] A native-image build produces a `forgelight` binary.
- [ ] The native binary runs `forgelight --help` and at least one implemented command (e.g. `init` or `status`) successfully.
- [ ] The reflection/resource config Spring Shell + SQLite JDBC need under native-image is present, so the binary does not fail at runtime.
- [ ] The native build is runnable via a documented Maven profile or command.

## Blocked by

- `01-project-skeleton`
