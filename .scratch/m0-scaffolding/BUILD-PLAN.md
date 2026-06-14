# M0 Build Plan — Hybrid (parallel where safe, interactive where load-bearing)

How M0 gets built. Read this at the start of each build session.

## Principles

- **Single repo → shared-surface contention.** Unlike ForgeLight's cross-repo
  design, every M0 slice lives in this one repo, so parallel slices collide on
  `pom.xml`, Spring wiring, command registration, and package layout (ADR-0007's
  same-repo merge contention). The mitigation is in Wave 0 (below).
- **Front-load the integration surface in slice 01** so later slices are purely
  **additive** in their own packages: slice 01 ships the *complete* `pom.xml`
  (all M0 dependencies), the full package skeleton, every command stub
  registered, the module layout, a proper `.gitignore`, and `AGENTS.md`. Done
  well, the parallel slices then touch no shared file.
- **Subagents follow TDD from the issue's acceptance criteria.** Backgrounded
  subagents can't use the interactive `/tdd` planning gate, but each issue's
  acceptance criteria are the behavior spec. Subagents run red-green-refactor
  against them, in their own git worktree. The human reviews the finished
  worktree.
- **The two fiddliest slices stay interactive:** 07 (worktree manager) and 08
  (crash recovery) are built with interactive `/tdd` under the human's eye, not
  fire-and-forget.
- **Commit after every slice; serial-merge worktrees with rebase** (the
  orchestrator session plays ForgeLight's merge choreography by hand).
- Build by hand with normal tooling. ForgeLight does not exist yet and is not
  used to build itself.

## Waves

| Wave | Slices | How |
|---|---|---|
| 0 | **01** + rich scaffolding (full pom, package skeleton, all command stubs, `.gitignore`, `AGENTS.md`) | sequential, careful — the enabler |
| 1 | **02, 03, 06** | parallel background subagents, each in its own worktree, TDD vs. issue criteria → serial-merge |
| 2 | **04** (parallel), **07** (interactive `/tdd`) | 04 ← 03; 07 ← 03 |
| 3 | **05, 09, 10, 11** (parallel), **08** (interactive `/tdd`) | 05 ← 02,03,04; 08 ← 04,07 |
| 4 | **12** native-image | sequential capstone |

Dependency facts: 01 blocks all. 02/03/06 ← 01. 04 ← 03. 07 ← 03. 05 ← 02,03,04.
08 ← 04,07. 09/10 ← 04. 11 ← 04,05. 12 ← 01.

## Fresh-session prompts (one session per wave; clear between)

**Wave 0 — slice 01 (do this first, alone):**
> Read CLAUDE.md, design.md, docs/adr/0004 and 0005 and 0024, and
> .scratch/m0-scaffolding/issues/01-project-skeleton.md plus
> .scratch/m0-scaffolding/BUILD-PLAN.md. Implement slice 01 as the "rich
> scaffolding" the build plan describes: a Maven + Spring Shell (Java 25) project
> where `forgelight --help` runs and every M0 command is registered (unbuilt ones
> reply "not yet implemented in M0"). Include the COMPLETE pom with all M0
> dependencies (SQLite JDBC, YAML/config, test libs), the full package skeleton,
> a proper .gitignore (target/, .forgelight/), and an AGENTS.md documenting how to
> build and test. Then commit.

**Wave 1 — parallel 02 / 03 / 06:**
> Read .scratch/m0-scaffolding/BUILD-PLAN.md. Execute Wave 1: spawn three parallel
> subagents (Agent tool, isolation: worktree, run_in_background), one each for
> .scratch/m0-scaffolding/issues/02, 03, and 06. Instruct each to implement its
> slice test-first (red-green-refactor) against the issue's acceptance criteria,
> respecting the ADRs and the domain glossary, and to stop at green with tests
> passing. When they finish, review each worktree, then serial-merge them onto
> the branch with rebase, running the full test suite after each merge, and commit
> each slice.

**Wave 2 — parallel 04, interactive 07:**
> Read BUILD-PLAN.md. Execute Wave 2: spawn one background subagent for issue 04
> (event log) test-first. Meanwhile build issue 07 (worktree manager) WITH me
> interactively using /tdd — it is load-bearing, so confirm the interface and
> behaviors with me and go red-green together. Merge 04, then 07, with rebase;
> commit each.

**Wave 3 — parallel 05/09/10/11, interactive 08:**
> Read BUILD-PLAN.md. Execute Wave 3: spawn parallel background subagents for
> issues 05, 09, 10, 11 (test-first vs. criteria). Build issue 08 (crash recovery)
> WITH me interactively using /tdd — it's the crown jewel. Serial-merge all with
> rebase, test after each, commit each.

**Wave 4 — capstone 12:**
> Read BUILD-PLAN.md and issue 12. Build the GraalVM native-image profile and
> verify the native `forgelight` binary runs `--help` and an implemented command.
> Commit.

## After each wave

- Run the full test suite; everything green before merging.
- Commit each slice (conventional commit; this repo's dev tracker is local
  markdown, so no REF trailer is required for ForgeLight's own commits).
- Update AGENTS.md if a build/test quirk was discovered.
- Optionally `/clear` and start the next wave fresh.
