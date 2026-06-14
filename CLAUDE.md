# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project status

**Pre-implementation.** The repository contains `design.md` — a complete architecture specification — but no code yet. The first milestone (M0) establishes scaffolding: config loading, SQLite store, multi-repo worktree manager, CLI skeleton, and adapter stubs. Read `design.md` before making any structural decisions.

## Planned stack

- **Language:** Java 25 (LTS); virtual threads for orchestration concurrency
- **CLI framework:** Spring Shell (entry point: `forgelight forge <STORY-KEY>`); GraalVM native-image for a native binary
- **Database:** SQLite via JDBC (single file at `.forgelight/`)
- **Agent backend:** Claude Code, driven via the `claude` CLI as a subprocess (v1 only; `AgentRunner` interface keeps this swappable — there is no first-party Java Agent SDK, so the CLI is the integration surface)
- **Primary integrations:** Jira (tracker), GitLab (SCM), Confluence (docs)

## Planned source layout

```
src/
├── core/
│   ├── state/          # SQLite store: stories, runs, gates, workspaces; append-only event log
│   └── orchestrator/   # per-story phase state machine; resumable
├── registry/           # forgelight.yaml loading; repo roles; environments; team conventions
├── workspace/          # multi-repo worktree lifecycle: create, prune, crash recovery
├── phases/
│   ├── plan/           # grill → prd → issues skill chain; knowledge hydration
│   ├── implement/      # AFK planner, wave scheduler, slice agents, merge choreography
│   ├── review/         # slice critics, story review, contract compatibility, budgets
│   ├── publish/        # MR chain, receipts, knowledge diffs, cleanup
│   └── verify/         # pending-test execution against environments; defect filing
├── gates/              # broker + channel plugin API
│   └── channels/terminal
├── agent/              # AgentRunner interface; Claude Code backend; sandcastle-style inner loop
├── executor/           # local-process backend (Docker later, same interface)
├── adapters/
│   ├── scm/gitlab
│   ├── tracker/jira
│   ├── docs/confluence
│   └── knowledge/      # org knowledge repo conventions, front-matter, derivation
├── ledger/             # event-log projections: receipts, autonomy scoring, reports
└── cli/                # init, forge, status, watch, logs, approve, resume, verify, report, show-prompt, clean
```

## Ubiquitous language

These terms are used precisely and consistently in code, prompts, comments, and docs. Misusing them is a bug.

| Term | Meaning |
|---|---|
| **Story** | One Jira issue handed over by a human (e.g. `PAY-1382`). The umbrella for everything below. |
| **Slice** | A tracer-bullet vertical subtask spanning all layers it touches, potentially across multiple repos. Materialized as a Jira subtask. Tagged `AFK` or `HITL`. |
| **Wave** | A set of slices with no unmet `blocked-by` dependencies, scheduled for parallel implementation. |
| **Workspace** | The filesystem a slice agent works in: one git worktree per touched repo, all on the slice branch. |
| **Story branch** | `forgelight/story/<STORY-KEY>` — cut from main in each affected repo at plan start. Integration branch slices merge into. |
| **Slice branch** | `forgelight/slice/<SLICE-KEY>` — cut from the story branch; one per slice, checked out as worktrees. |
| **Phase** | One of five lifecycle stages: plan, implement, review, publish, verify. |
| **Run** | One agent invocation: a prompt, an iteration loop, an outcome, a cost. |
| **Forge** (command) | `forgelight forge <STORY-KEY>` — the top-level command that hands a Story to the factory and drives it through the full lifecycle. Chosen over `run` to fit the forge metaphor *and* to avoid colliding with **Run** (one agent invocation); there is no `run` command alias. |
| **Gate** | A durable point where the lifecycle waits for a human decision. Planned or escalated. |
| **Channel** | A plugin that delivers notifications and gate requests to humans (terminal first). |
| **Registry** | The configured set of repos the factory may operate on, each with a role. |
| **Repo role** | `service`, `client`, `contracts`, `qa-automation`, `knowledge`. |
| **Receipt** | The auto-generated per-story summary (attention, cost, autonomy, quality) posted to Jira. |
| **Autonomy score** | RAG grade of how well the AFK promise held: green / amber / red, always with reasons. |
| **Event log** | Append-only table of everything the factory does. Single source for legibility, receipts, and value ledger. |

## Core design invariants

These constraints shape every implementation decision — violating them requires an ADR.

**Jira is the system of record for the plan.** The internal SQLite store records only execution state (runs, gates, workspaces, phase transitions). The slice dependency graph must be fully rehydratable from Jira at any time. This means `blocked-by` edges, AFK/HITL tags, and repo annotations live as structured Jira subtask fields, not in `.forgelight/`.

**The event log is append-only and complete from day one.** Every phase transition, gate open/close, run start/stop, merge, escalation, and MR action emits a complete event with timestamps, actor, cost, and `planned | unplanned` tag. Never retrofit this later.

**Planned touchpoints never affect the autonomy score.** Only unplanned escalations (review budget exhausted, unresolved conflict, stall, out-of-scope write) count against the score. This invariant removes incentive to strip safety gates.

**All seams are interfaces with exactly one v1 implementation.** `Tracker`, `Scm`, `Docs`, `Channel`, `AgentRunner`, `Executor`, `KnowledgeStore`, `Environments`. New implementations slot in; no code should import concrete adapter classes directly.

**A workspace directory is the `Executor` contract.** The interface is `execute(workspaceDir, agentInvocation, env) → runResult`: the workspace dir carries all *state* (code, git state, worktrees) — local-process and Docker executors share the interface because all *stateful* coupling lives there. This requires a discipline held from M0: **all agent configuration is workspace-local** — `PreToolUse` config in `.claude/settings.json` in the workspace, the `commit-msg` hook in the worktree, the allowlist in `.forgelight/slice.json`. No host-global `~/.claude` config, or Docker won't slot in. Build network/registry access is per-executor static config, not part of the contract (ADR-0024).

**Slice agents receive, never search.** Context assembly is the orchestrator's job — the agent's prompt includes the subtask, PRD decisions, CONTEXT.md, relevant ADRs, and pattern registry entries. Agents do not browse or search; they act on what they receive.

## The five seams (keep these interfaces clean)

```ts
interface Tracker    // Jira: stories, subtasks, fields, comments, baseline reads
interface Scm        // GitLab: MRs, dependencies, deployments API
interface Docs       // Confluence: knowledge and report projections
interface Channel    // Terminal (v1): notification + gate decision delivery
interface AgentRunner // Claude Code (v1): prompt → outcome + token cost + run cost
                     // Must accept a model parameter per role (FinOps lever)
interface Executor   // Local process (v1): workspace dir → run result
                     // Docker is the designed second implementation
```

## Milestones (build order)

| Milestone | Contents |
|---|---|
| **M0** | Registry + config loading; SQLite store + event log; multi-repo worktree manager with crash recovery; CLI skeleton; Jira + GitLab adapter stubs. |
| **M1** | One story end-to-end on a two-repo fixture (contracts + service): plan → single sequential slice → critic review → MRs raised. Terminal gates, attached and detached. Resumability. |
| **M2** | Wave scheduling and parallel slices; multi-repo slice workspaces; `AGENTS.md` in context assembly; serialized merges with rebase-agent conflict handling; review budgets; escalated gates; `watch` / `show-prompt` / `status`. |
| **M3** | Contract-role behaviors: compatibility checks in review, contracts-first in scheduling and MR chains; GitLab MR dependencies; `to-issues` repo/contract annotations. |
| **M4** | Org knowledge repo conventions + plan-phase hydration + knowledge diffs through publish; post-story retro step proposing `AGENTS.md` and pattern-registry updates as MRs; receipts with autonomy scoring; `forgelight report`. |
| **M5** | QA-role behaviors; pending-test generation; `forgelight verify` against a configured dev environment; defect filing; deferred QA MR. |
| **M6** | Slack/Teams channels; Confluence projections; Docker `Executor`; GitLab deployment-webhook trigger. |
| **M7** | The Forge: hosted orchestrator + API; thin-client mode; in-flight story registry; multi-tenant identity. |

The **two-repo fixture** (toy contracts repo + one service) built in M1 is permanent — it is the factory's integration test bed. "The fixture story ships green, unattended, end to end" is the north-star regression for every release.

## Gate model

Gates are state; channels are adapters. The orchestrator writes a durable gate record (`awaiting-approval`); channels deliver and collect decisions. The three decisions are `approve`, `reject`, and `revise` — `revise` routes the agent back with human feedback, making HITL useful rather than binary.

Planned gates: HITL-tagged slices in `agent-checkpointed` mode (plan-of-attack + pre-merge checkpoints) or `human-owned` mode (factory provisions workspace, human authors the diff).

Escalated gates: review budget exhausted, unresolved rebase conflict, agent stall or timeout, agent touching repos outside its slice annotations.

## Knowledge layer conventions

- `CONTEXT.md` — glossary only (per repo); `CONTEXT-MAP.md` — intra-repo map when a repo holds multiple bounded contexts
- `docs/adr/` — repo-scoped architecture decisions
- `AGENTS.md` — operational knowledge (how to run the repo: containers needed, codegen steps, etc.)
- Org knowledge repo (role: `knowledge`) — org ADRs (`docs/adr/`), org glossary (`ORG-CONTEXT.md`), org context map (`ORG-CONTEXT-MAP.md`), pattern registry. Org-scope files take an `ORG-` prefix to avoid colliding with per-repo names (ADR-0020).

Content in the wrong file is review feedback. `AGENTS.md` is operational; `CONTEXT.md` is definitional; ADRs are decisions; the pattern registry is reusable design.

## Commit conventions

Agents produce conventional commits with a Jira key as a `REF:` trailer:

```
type(scope): description

REF: <STORY-KEY>
```

The REF is always a **top-level work-item key** (story / bug / defect / spike), **never a subtask (slice) key** — so a story's commits roll up trivially in git (`git log --grep`). Slice traceability lives in the slice **branch name** (`forgelight/slice/<SLICE-KEY>`), which Jira's GitLab integration surfaces on the subtask. Branch and commit formats are configurable org policy (defaults in ADR-0019); the commit-validation hook validates against the configured format and rejects nonconforming commits before a slice may merge.

## Design decisions

The architecture has been hardened into ADRs in `docs/adr/` (0001–0029); the
`design.md` §14 decision log maps each question to its resolving ADR. Most former
open decisions are now resolved (e.g. autonomy weighting → ADR-0012, squash vs.
preserve → ADR-0016, HITL checkpoints → ADR-0028, verify contention → ADR-0017,
retro scope → ADR-0021). Genuinely-open items remain flagged **OPEN** in §14:
the Forge client/server split (#11) and multi-tenancy/auth (#14), knowledge
governance (#13), scope-discovery bootstrap (#15), and a deeper credentials
threat-model pass (#8). Read the relevant ADRs before changing an area.

## Agent skills

This repo is configured for Matt Pocock's engineering skills (`to-prd`,
`to-issues`, `triage`, `diagnose`, `tdd`, etc.). Their per-repo configuration
lives in `docs/agents/`:

- **Issue tracker** (`docs/agents/issue-tracker.md`) — local markdown under
  `.scratch/<feature-slug>/`. PRDs are `PRD.md`; issues are
  `issues/<NN>-<slug>.md`. This is ForgeLight's *own* development tracker, not the
  Jira/GitLab integrations the product drives.
- **Triage labels** (`docs/agents/triage-labels.md`) — the five canonical roles,
  recorded as a `Status:` line.
- **Domain docs** (`docs/agents/domain.md`) — ADRs in `docs/adr/`, glossary in
  `CONTEXT.md` (lazy), org-scope knowledge with `ORG-` prefixes (ADR-0020).