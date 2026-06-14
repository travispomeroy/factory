# PRD: M0 — Scaffolding & Foundations

Status: ready-for-agent
Milestone: M0
Source: design.md (§3–§13) + docs/adr/0001–0029

## Problem Statement

As the team building ForgeLight, we have a complete architecture (design.md +
29 ADRs) but no implementation. Each later milestone (M1–M7) delivers a slice of
factory capability, but none of them can be built until the foundational substrate
they all share exists: a way to declare the repo **registry**, a durable and
resumable record of execution state, a multi-repo git **workspace** manager, a CLI
to drive it, and the **seam** interfaces every milestone plugs its implementations
into. There is nothing to build M1 on top of yet.

Two pieces of this foundation are explicitly described as impossible to add later
in good conscience — the **append-only event log** (must be complete from day one)
and the crash-recoverable **multi-repo worktree manager** (the fiddliest, most
load-bearing component). If the foundation is laid wrong, M1–M7 are built on sand.

## Solution

As the team building ForgeLight, we want a scaffolding milestone that establishes
every foundation the later milestones rely on, so that M1–M7 add implementations
into clean seams rather than reshaping the base. (Once built, M0's own surface is
exercised by an **operator** running the CLI — that is the actor in the
operator-facing stories below.)

M0 delivers:

- **`forgelight init`** scaffolds a project: a `.forgelight/` directory, the SQLite
  store, and a starter `forgelight.yaml`.
- A validated **`forgelight.yaml` registry** declaring repos (remote, role, check
  command), environments, concurrency/cost limits, model-per-role routing, and
  branch/commit policy.
- A single-file **SQLite store** recording all execution state, with a
  **complete-from-day-one append-only event log** using write-ahead intent.
- A **multi-repo worktree manager** that creates, lists, prunes, and
  **crash-recovers** workspaces against real git repos, reconciling by observation.
- A **Spring Shell CLI** exposing the full command surface — real where M0
  supports it (`init`, `status`, `clean`, `resume`), stubbed where later
  milestones fill in.
- All **eight seam interfaces** defined (`Tracker`, `Scm`, `Docs`, `Channel`,
  `AgentRunner`, `Executor`, `KnowledgeStore`, `Environments`), with v1 Jira/GitLab
  adapter **stubs** behind the `Tracker`/`Scm` seams.

No story flows end-to-end yet — that is M1. M0 is the substrate.

## User Stories

### Project init & configuration

1. As an operator, I want to run `forgelight init` in a directory, so that a `.forgelight/` workspace root and an empty SQLite store are created ready for use.
2. As an operator, I want `forgelight init` to write a commented starter `forgelight.yaml`, so that I have a template to fill in rather than a blank file.
3. As an operator, I want `forgelight init` to be idempotent and refuse to clobber an existing `.forgelight/`, so that I cannot accidentally destroy execution state.
4. As an operator, I want the registry loaded and validated from `forgelight.yaml`, so that a malformed config fails fast at startup with a precise, line-aware error rather than midway through a run.
5. As an operator, I want each repo entry to declare a remote, a **role** (`service`, `client`, `contracts`, `qa-automation`, `knowledge`), and a check command, so that role-driven behavior and per-repo checks are configured in one place.
6. As an operator, I want validation to reject an unknown role or a repo missing required fields, so that role-driven logic later can trust the registry.
7. As an operator, I want to declare an `environments` section (dev first: name, base URL, deployment-detection method), so that the verify phase has its targets configured even though M0 does not use them yet.
8. As an operator, I want to configure concurrency caps (global and per-story) and a per-story cost ceiling, so that the budget and concurrency machinery (ADR-0009) has its inputs from the start.
9. As an operator, I want to configure model-per-role routing, so that the FinOps lever exists in config even if M0 ships one model.
10. As an operator, I want branch- and commit-naming policy to be configurable with the ADR-0019 defaults (`forgelight/story|slice/<KEY>`, `REF: <STORY-KEY>` trailer), so that org overrides are possible later without code changes.
11. As an operator, I want an optional per-repo `team-conventions.yaml` reference recognized (parsed, not yet consumed), so that the notification-routing format ships with M0.

### State store & event log

12. As the orchestrator, I want a single-file SQLite store under `.forgelight/`, so that all execution state lives in one portable, inspectable place.
13. As the orchestrator, I want tables for stories, runs, gates, workspaces, and phase transitions, so that the per-story state machine has durable backing.
14. As the orchestrator, I want an append-only event log table carrying timestamp, actor (agent/human/system), cost where applicable, and a `planned | unplanned` tag on human touchpoints, so that legibility, receipts, and the value ledger have one complete source.
15. As a maintainer, I want every event type the system will ever emit defined in the schema from day one (phase transition, gate open/close/decision, run start/stop, merge intent/commit, escalation, MR action), so that later milestones only emit events, never retrofit the log.
16. As the orchestrator, I want side-effecting steps to emit a **write-ahead intent** event before the action and a completion event after (ADR-0006), so that resume can detect suspect steps by the missing completion.
17. As the orchestrator, I want the event log to be strictly append-only (no updates or deletes) with monotonic ordering, so that the audit trail and gate-decision immutability (ADR-0023) hold.
18. As a maintainer, I want a place in the schema for stored, fully-resolved prompt artifacts per run, so that `show-prompt` and audit work once runs exist in M1.
19. As the orchestrator, I want to record gate records with an atomic state transition (`awaiting → decided`), so that first-writer-wins gate resolution (ADR-0023) is supported by the store from the start.
20. As an operator, I want the store to map ForgeLight's terminal transition to a configurable Jira workflow state, so that orgs gating "Done" on QA can remap it — declared in config even if unused in M0.

### Multi-repo worktree / workspace manager

21. As the orchestrator, I want to create a **workspace** as a parent directory with one git worktree per touched repo (ADR-0002), so that a single agent can later operate across repos with one CWD.
22. As the orchestrator, I want the workspace layout uniform even for a single repo (parent dir + one subdir), so that the `Executor` contract is one shape.
23. As the orchestrator, I want worktrees cut on the correct branch (`forgelight/slice/<KEY>` from `forgelight/story/<KEY>`), so that branch topology matches §6 from the first commit.
24. As the orchestrator, I want all agent configuration (PreToolUse hook config, `commit-msg` hook, allowlist) written **workspace-local** (ADR-0024), so that the future Docker executor slots in by bind-mounting the workspace.
25. As an operator, I want `forgelight clean` to prune stale workspaces and worktrees left by crashed runs, so that the filesystem does not accumulate orphans.
26. As the orchestrator, I want crash-recovery to reconcile by observation: `git worktree list` is truth — prune orphan worktrees with no store row, recreate store rows whose worktree is missing, and clear stale `git worktree` admin entries (ADR-0006), so that resume is robust to crashes mid-worktree-operation.
27. As the orchestrator, I want worktree creation and store recording wrapped in write-ahead intent, so that a crash between `git worktree add` and the DB insert is detectable and reconcilable.
28. As a maintainer, I want the worktree manager exercised against real throwaway git repos, so that its behavior is verified against real git semantics rather than a fake.

### CLI surface

29. As an operator, I want a Spring Shell CLI with the full command surface present (`init`, `forge`, `status`, `watch`, `logs`, `approve`, `resume`, `verify`, `report`, `show-prompt`, `clean`), so that the shape of the tool is established; commands not yet supported return a clear "not yet implemented in M0" message. (The entry command is `forge`, not `run` — per commit 71f8499; `run` is reserved as the ubiquitous-language term for one agent invocation and is never a command.)
30. As an operator, I want `forgelight status` to read the store and list known stories, their phase, and any parked gates, so that I can see execution state at a glance.
31. As an operator, I want `forgelight resume` to run crash-recovery reconciliation and report what it reconciled, so that I can recover after a crash and see what happened.
32. As an operator, I want `forgelight clean` to show what it would prune and act on confirmation, so that I do not destroy state unintentionally.
33. As an operator, I want a non-zero exit code and a readable error when I run a command outside an initialized `.forgelight/` project, so that failures are obvious in scripts.
34. As an operator, I want the CLI runnable as a native binary (GraalVM native-image target), so that startup is fast and distribution does not require a JVM.

### Seams & adapter stubs

35. As a maintainer, I want all eight seams defined as interfaces (`Tracker`, `Scm`, `Docs`, `Channel`, `AgentRunner`, `Executor`, `KnowledgeStore`, `Environments`), so that every later milestone implements against a stable contract.
36. As a maintainer, I want no code to import a concrete adapter class — only the interface — so that the swappability invariant holds from day one.
37. As a maintainer, I want `Tracker` (Jira) and `Scm` (GitLab) shipped as **stubs** that honor the interface without calling live services, so that M1 can wire real adapters without reshaping callers.
38. As a maintainer, I want the `AgentRunner` interface to return token counts and run cost and accept a model parameter per role (ADR-0005), so that the FinOps and receipt machinery has its contract even before a real runner exists.
39. As a maintainer, I want the `Executor` interface shaped as `execute(workspaceDir, agentInvocation, env) → runResult` (ADR-0024), so that local-process and future Docker executors share one contract.
40. As a maintainer, I want all credentials confined to the orchestrator/adapter layer with none injected into any future agent process by default (ADR-0010), so that the credential boundary is correct from the foundation up.

### Orchestrator skeleton

41. As the orchestrator, I want a per-story phase state machine skeleton backed by the store, so that phase transitions are recorded and resumable even before phases do real work.
42. As a maintainer, I want phases modeled as a configurable lifecycle rather than hardcoded (§11), so that event-triggered phases (verify) and future profiles slot in.

## Implementation Decisions

- **Stack:** Java 25 (LTS) + Spring Shell; SQLite via JDBC; GraalVM native-image as the distribution target; virtual threads available for the orchestration concurrency primitives (ADR-0004). A programmatic core API with a thin Spring Shell CLI over it.
- **`registry/` module:** loads and validates `forgelight.yaml` into an immutable `Registry` model (repos with remote/role/check-command, environments, concurrency caps, cost ceiling, model-per-role, branch/commit policy, Jira-workflow-state mapping). Validation is fail-fast with field/line-aware errors. `team-conventions.yaml` is parsed into a model but not yet consumed.
- **`core/state/` module:** the SQLite store and the append-only event log. Schema covers stories, runs (incl. a column for the stored resolved-prompt artifact), gates (with an atomic `awaiting → decided` transition), workspaces/worktrees, phase transitions, and the event log. The full event-type enumeration is defined now; M0 emits the subset it generates (init, phase transition, workspace create/prune, gate record lifecycle), but the schema is complete. Event log enforces append-only + monotonic ordering. Write-ahead intent (intent event → side effect → completion event) is the recording pattern for all side-effecting operations.
- **`workspace/` module:** the multi-repo worktree manager. Creates a workspace as a parent dir with one worktree per repo (uniform at N=1), on `forgelight/slice/<KEY>` from `forgelight/story/<KEY>`. Installs the `commit-msg` hook and PreToolUse/allowlist config **workspace-local**. Lifecycle: create, list, prune, and crash-recovery reconciliation by observation against `git worktree list`. This is the highest-risk component; budget time accordingly.
- **`cli/` module (Spring Shell):** all commands registered. `init`, `status`, `clean`, `resume` are functional; the rest return a clear not-yet-implemented response. Commands operate over the core API, not directly over SQLite/git. Non-zero exit + readable error outside an initialized project.
- **`adapters/`, `agent/`, `executor/`, `gates/`, `ledger/` modules:** the eight seam interfaces defined. `Tracker` and `Scm` ship stub implementations behind the interfaces. `AgentRunner` returns usage/cost + accepts model-per-role; `Executor` is `execute(workspaceDir, invocation, env) → runResult`. No concrete-adapter imports outside the wiring layer.
- **`core/orchestrator/` module:** a store-backed per-story phase state machine skeleton; phases configured as a lifecycle list, not hardcoded. Records and resumes transitions; real phase work arrives M1+.
- **Credential boundary (ADR-0010):** any credential handling that exists in M0 (e.g., git remote auth for the worktree manager) lives in the orchestrator/adapter layer; the design provides no path for injecting third-party tokens into agent processes.

## Testing Decisions

A good test asserts **external behavior at the highest honest seam**, never implementation details. Use real substrates where the component's behavior *is* its interaction with that substrate; use fakes for external services.

- **CLI surface (top seam):** drive `init`/`status`/`clean`/`resume` via Spring Shell's programmatic test API; assert exit codes, output, and durable side effects (`.forgelight/` created, store rows, worktrees present/pruned). Covers M0's end-to-end flows.
- **Registry/config loader (pure-function seam):** feed `forgelight.yaml` fixtures — valid, malformed, unknown-role, missing-field, environment edge cases — and assert the parsed `Registry` or the precise validation error. No I/O beyond the fixture.
- **State store + event log (contract seam, real temp SQLite):** exercise the store's public API against a temp DB; assert the append-only invariants (immutable, monotonic, complete), write-ahead intent recording, and the atomic gate `awaiting → decided` transition (including a concurrent second decision becoming a no-op, ADR-0023).
- **Workspace/worktree manager (contract seam, real git temp repos):** against throwaway real git repos, assert workspace creation (parent dir + one worktree per repo, correct branches), workspace-local hook placement, prune, and — the core of M0 — crash-recovery reconciliation: orphan worktree with no store row, store row with missing worktree, stale `git worktree` admin entries.
- **`Tracker`/`Scm` interfaces (fakes, never live services):** assert the stub honors the interface contract and that callers depend only on the interface. No network calls in tests, which also keeps the credential boundary clean.

**Prior art:** none — this is the greenfield foundation. M0 establishes the testing conventions (the **two-repo fixture** of M1 is the permanent integration bed; M0's real-git/real-SQLite/fakes split is the unit/contract convention every later milestone follows).

## Out of Scope

- Any real agent run, skill-chain (`grill`/`to-prd`/`to-issues`) execution, or `AgentRunner` implementation — M1.
- Real Jira/GitLab adapter behavior (live API calls, MRs, subtask writes) — M1 (`Tracker`/`Scm` are stubs in M0).
- Wave scheduling, parallel slices, merge choreography, rebase-agent, critic/story review, gates beyond their durable records — M2+.
- Contract compatibility checks, knowledge hydration, receipts/autonomy scoring, `forgelight report` — M3/M4.
- Verify phase, environments consumption, defect filing — M5.
- Docker `Executor`, Slack/Teams channels, Confluence projections — M6.
- The Forge (hosted orchestrator, multi-tenancy) — M7.

## Further Notes

- M0's intent is **foundation for the full reach of M1–M7**: define all eight seams and the complete event-log schema now, even where only a subset is exercised, so later milestones only add implementations and emit events — never reshape the base.
- The two design-flagged "retrofit-impossible / fiddliest" pieces — the append-only event log and the crash-recoverable worktree manager — are the quality fulcrum of M0. Over-invest in their tests.
- Branch/commit policy, model-per-role, environments, and the Jira-workflow-state mapping are all configured (not just hardcoded) so the ADR-driven flexibility exists from the start.
- The two-repo fixture (toy `contracts` OpenAPI repo + one `service`, per ADR-0003) is an M1 deliverable, but M0's worktree-manager tests can use minimal throwaway git repos as a precursor.
