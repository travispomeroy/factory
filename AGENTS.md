# AGENTS.md — operational knowledge for building ForgeLight

How to build, run, and test this repository. This is *operational* knowledge
(per the project's knowledge-layer conventions: `AGENTS.md` is how-to-run,
`CONTEXT.md` is definitional, ADRs are decisions). For *what* ForgeLight is and
its invariants, read `CLAUDE.md`, `design.md`, and `docs/adr/`.

> ForgeLight does not exist yet and is **not** used to build itself. Build M0 by
> hand with normal tooling (`.scratch/m0-scaffolding/BUILD-PLAN.md`).

## Stack

- **Java 25** (Corretto 25 verified). Language level is pinned via the
  `java.version` property in `pom.xml`.
- **Maven** (wrapper-less; uses the system `mvn`, 3.9.x verified).
- **Spring Boot 4.0.x** + **Spring Shell 4.0.x** — the CLI command surface
  (ADR-0004). Command annotations are `org.springframework.shell.core.command.annotation.@Command`.
- **SQLite** via `org.xerial:sqlite-jdbc` — the single-file state store.
- **GraalVM native-image** is the distribution target (wired in M0 slice 12).

## Build & test

```bash
mvn test            # compile + run the unit/contract suite
mvn verify          # full build incl. integration-test phase
mvn package         # build the runnable jar into target/
```

A clean checkout builds and tests with a single `mvn test`.

## Running the CLI

```bash
mvn spring-boot:run                              # interactive shell
mvn spring-boot:run -Dspring-boot.run.arguments=help   # one-shot: list commands
java -jar target/forgelight-*.jar help           # after `mvn package`
```

The full M0 command surface (`init`, `status`, `watch`, `logs`, `approve`,
`resume`, `verify`, `report`, `show-prompt`, `clean`, `forge`) is registered.
`forge` is the primary entry point (`forgelight forge <STORY-KEY>`); it is named
`forge`, not `run`, to avoid colliding with the domain term *Run*.
Commands not yet built reply `'<cmd>' is not yet implemented in M0.` — never a
stack trace.

## Layout

Source mirrors the module map in `CLAUDE.md` under the `dev.forgelight` base
package (`core.state`, `core.orchestrator`, `registry`, `workspace`, `phases.*`,
`gates`, `agent`, `executor`, `adapters.*`, `ledger`, `cli`). Each package has a
`package-info.java` describing its responsibility and the slice that fills it in.

## Testing conventions (from the M0 PRD)

Assert external behavior at the highest honest seam; use real substrates where a
component's behavior *is* its interaction with that substrate:

- **CLI** — drive commands through Spring Shell's test client (`@ShellTest` +
  `ShellTestClient.sendCommand(...)`); assert output and durable side effects.
- **Registry/config** — feed `forgelight.yaml` fixtures; assert the parsed model
  or the precise validation error.
- **State store + event log** — exercise the public API against a temp SQLite DB;
  assert the append-only / monotonic / atomic-gate invariants.
- **Worktree manager** — run against throwaway real git repos, not a fake.
- **`Tracker`/`Scm`** — use the stubs; never call live services in tests.

## Notes / quirks

- The `@ShellTest` slice does not component-scan the app by itself; pair it with
  `@ContextConfiguration(classes = ForgelightApplication.class)` so command beans
  load (see `CliSmokeTest`).
- A harmless JVM warning about Mockito self-attaching and native-access may print
  during tests on JDK 25; it does not affect results.
