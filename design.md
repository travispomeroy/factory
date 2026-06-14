# ForgeLight — Design

**Status:** Draft for review · **Date:** 2026-06-12

ForgeLight is an autonomous software factory. An engineer hands it a Jira key; the factory hands
back reviewable merge requests across every affected repository, with the story planned,
implemented, reviewed, and published largely while the engineer is away from keyboard. Humans appear
exactly where they are configured to appear — and the factory grades itself on how well it kept that
promise.

---

## 1. Vision

Most AI coding tools accelerate an individual engineer inside an editor. ForgeLight orchestrates the
*delivery lifecycle* of a story: it owns the path from "product owner hands over a Jira" to "merge
requests raised in GitLab, in the right order, across every repo the feature touches." Three
convictions shape the design:

**AFK by default, HITL by design.** Agents work unattended through long stretches. Human involvement
is a configured property of the workflow (a grilling session, a plan approval, a QA review), not an
accident of the tooling. When humans are pulled in *unexpectedly*, that is a measured defect of the
run, not business as usual.

**Distributed systems are the first-class case.** A real feature in a service-oriented organization
is a deep vertical slice: a contract change, two service changes, a client change, automation
coverage — spread across multiple repositories. ForgeLight plans, implements, and publishes that
slice as one coordinated unit, using contracts as the coordination spine and dependency-ordered
merge requests as the output.

**The factory must speak for itself.** To engineers, through total legibility of what agents are
doing and why. To budget holders, through a value ledger built from the factory's own event log and
the customer's own Jira baselines — never vendor benchmarks. To the organization, through a
knowledge flywheel that makes every story leave the org smarter than it found it.

### 1.1 Non-goals

- **Deployment.** The factory's responsibility ends at raised MRs (plus post-deploy verification of
  QA automation). CI/CD pipelines, environments promotion, and release management belong to the
  customer's existing tooling.
- **Sandboxing (v1).** Agents run as local processes against git worktrees. OS-level isolation (
  Docker or similar) is deliberately deferred and reserved behind the `Executor` seam; agent-level
  guardrails (permission modes, constrained working directories) compensate in the interim.
- **An education product.** No tutorial modes, lesson tracks, or AI-concepts curricula. The
  legibility principle (§10) delivers learning-by-osmosis as a free side effect of glass-box design.
- **Individual surveillance.** Metrics attribute to stories and team aggregates, never to
  per-engineer leaderboards. This is a product value, not merely a default.
- **An IDE assistant or chat agent.** ForgeLight is a lifecycle orchestrator invoked from the
  terminal; it complements, rather than replaces, interactive tools like Claude Code used directly.

### 1.2 Prior art and lineage

- **[sandcastle](https://github.com/mattpocock/sandcastle)** (Matt Pocock): the inner run engine.
  ForgeLight reuses its core ideas nearly intact — git-worktree isolation, the bounded iteration
  loop with a completion signal, prompt templating with `{{KEY}}` substitution and `` !`command` ``
  dynamic context, lifecycle hooks, timeouts. ForgeLight drops the Docker bind-mount (worktrees are
  used directly) and generalizes one worktree to a multi-repo *workspace*.
- **[Matt Pocock's engineering skills](https://github.com/mattpocock/skills)**: `grill-with-docs`,
  `to-prd`, and `to-issues` form the plan phase. ForgeLight wraps these skills with tracker adapters
  and one template extension (per-slice repo annotations) rather than forking them.

---

## 2. Vocabulary

ForgeLight practices the ubiquitous language it preaches. These terms are used consistently in code,
prompts, docs, and UI.

| Term               | Meaning                                                                                                                                                                                                         |
|--------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| **Story**          | The unit a human hands over: one Jira issue (e.g. `PAY-1382`). The umbrella for everything below.                                                                                                               |
| **Slice**          | A tracer-bullet vertical subtask of a story: a thin but *complete* end-to-end path through every layer it touches, potentially spanning multiple repos. Materialized as a Jira subtask. Tagged `AFK` or `HITL`. |
| **Wave**           | A set of slices with no unmet `blocked-by` dependencies, scheduled for parallel implementation.                                                                                                                 |
| **Workspace**      | The filesystem a slice agent works in: one git worktree per repo the slice touches, all on the slice branch.                                                                                                    |
| **Story branch**   | `forgelight/story/<STORY-KEY>` (e.g. `forgelight/story/PAY-1382`) — cut from main in each affected repo at plan start; the integration branch slices merge into.                                                |
| **Slice branch**   | `forgelight/slice/<SLICE-KEY>` (e.g. `forgelight/slice/PAY-1384`, the subtask's key) — cut from the story branch; one per slice, checked out as worktrees in the slice's workspace.                             |
| **Phase**          | One of the five lifecycle stages: plan, implement, review, publish, verify.                                                                                                                                     |
| **Run**            | One agent invocation (planner, implementer, critic, QA): a prompt, an iteration loop, an outcome, a cost.                                                                                                       |
| **Gate**           | A durable point where the lifecycle waits for a human decision. **Planned** gates are configured in advance; **escalated** gates are triggered by surprises.                                                    |
| **Channel**        | A plugin that delivers notifications and gate requests to humans (terminal first; Slack/Teams/email later).                                                                                                     |
| **Registry**       | The configured set of repos the factory may operate on, each with a role.                                                                                                                                       |
| **Repo role**      | `service`, `client`, `contracts`, `qa-automation`, `knowledge` — drives role-specific behavior per phase.                                                                                                       |
| **Receipt**        | The auto-generated per-story summary (attention, cost, autonomy, quality) posted to the Jira story.                                                                                                             |
| **Autonomy score** | The RAG grade of how well the AFK promise held: green / amber / red, always with reasons.                                                                                                                       |
| **Knowledge repo** | The org-level git repository of ADRs, glossary, context map, and pattern registry.                                                                                                                              |
| **Event log**      | The append-only record of everything the factory does, with timestamps and costs. Single source for legibility, receipts, and the value ledger.                                                                 |

---

## 3. The lifecycle

Five phases. The first is attached and human-collaborative by design; the middle three flow AFK with
gates; the last is event-triggered after deployment.

```
forgelight PAY-1382
      │
      ▼
 ┌─────────┐   ┌────────────┐   ┌─────────┐   ┌──────────┐    (deploy to dev)   ┌──────────┐
 │  PLAN   │──▶│ IMPLEMENT  │──▶│ REVIEW  │──▶│ PUBLISH  │ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─▶ │  VERIFY  │
 │attached │   │ AFK waves  │   │ AFK +   │   │ MRs per  │                      │ QA agent │
 │grilling │   │ per slice  │   │escalate │   │ repo     │                      │ vs env   │
 └─────────┘   └────────────┘   └─────────┘   └──────────┘                      └──────────┘
```

### 3.1 Plan (attached; HITL by design)

Entry point: `forgelight <JIRA-KEY>`. The engineer stays at the terminal for this phase; approval is
woven into the skills themselves, so no separate gate machinery fires here.

1. **Hydrate.** ForgeLight cuts `forgelight/story/<STORY-KEY>` branches in the repos in scope and
   assembles a planning workspace on them, plus the org knowledge repo. Scope is determined by, in
   order: an explicit `--repos` hint, the context map's domain ownership, or — failing both — a
   question asked during grilling (§14, #15). The planning agent is instructed to consult the
   context map for domain ownership, and to search org ADRs and the pattern registry for prior art —
   and to *lead with it* ("team payments made a relevant decision in ADR-0042; should this story
   reuse the idempotent-consumer pattern?"). This is the anti-duplicate-work mechanism: relevant
   knowledge is injected, not waited for.
2. **Grill** (`grill-with-docs`). A one-question-at-a-time interview that stress-tests the plan
   against the codebase, per-repo `CONTEXT.md` glossaries, and ADRs (repo-level and org-level),
   updating documentation inline as decisions crystallize. Doc updates are committed to the story
   branches in the planning workspace, so they flow into the story's MRs like every other change. If
   grilling reveals additional repos in scope, their story branches are cut on demand. If a story is
   abandoned after grilling, the documentation commits are not lost: `forgelight clean` offers to
   salvage them as a docs-only MR before pruning, since terminology and decisions clarified during
   grilling are durable knowledge even when the feature dies.
3. **PRD** (`to-prd`). Synthesizes the session into a PRD. ForgeLight's tracker adapter appends it
   to the original Jira description, *beneath* the human-authored portion — the story carries both
   the human intent and the agent-curated implementation plan.
4. **Decompose** (`to-issues`). Breaks the PRD into tracer-bullet slices; quizzes the engineer on
   granularity, dependencies, and HITL/AFK tagging; publishes approved slices as subtasks on the
   story in dependency order. ForgeLight extends the issue template with structured per-slice
   annotations: **repos touched** and **contract changes**, the data the scheduler and publish phase
   consume.

Exit state: the Jira story holds the PRD and a tagged, dependency-ordered subtask graph. The
engineer can walk away.

### 3.2 Implement (AFK)

The **AFK planner** rehydrates the slice graph from Jira (`blocked-by` edges, AFK/HITL tags, repo
annotations) and schedules **waves**: topological order first, refined by a heuristic that avoids
placing same-repo slices likely to touch overlapping areas in the same wave.

For each slice in a wave, ForgeLight provisions a **workspace** — one worktree per touched repo,
each on `forgelight/slice/<SLICE-KEY>` cut from that repo's `forgelight/story/<STORY-KEY>` branch —
and starts a slice agent using the sandcastle-style inner loop (bounded iterations, completion
signal, timeout). The agent receives: the subtask, the PRD's implementation and testing decisions,
relevant `CONTEXT.md` files and ADRs, applicable pattern-registry entries, and the updated
contracts. A multi-repo slice is implemented by a *single* agent with full visibility across its
worktrees — this is how a tracer bullet (proto → service → service → client) is cut coherently.

Conventional commits are enforced at the source: slice-agent prompts require
`type(scope): description` with a `REF: <STORY-KEY>` trailer — the *story* (top-level) key, never
the subtask key, so a story's commits roll up trivially in git while slice traceability lives in the
slice branch name `forgelight/slice/<SLICE-KEY>` (which Jira's integration surfaces on the subtask).
Branch and commit formats are configurable org policy (ADR-0019); a commit-validation hook rejects
nonconforming commits before a slice may merge.

HITL-tagged slices run in one of two declared modes rather than unattended. **`agent-checkpointed`
** (default): a slice agent implements, but pauses at declared checkpoints — plan-of-attack, and
pre-merge — each a planned gate where the human can approve, reject, or `revise` with guidance. *
*`human-owned`**: the factory provisions the workspace and branches, assigns the subtask, parks at a
planned gate, and once the human signals completion, the slice re-enters the normal flow — including
the per-slice critic review, which applies regardless of who authored the diff. The mode is chosen
during `to-issues` decomposition alongside the HITL tag itself.

### 3.3 Review (AFK, with escalation)

Two layers, catching disjoint failure classes:

**Per-slice review gates the merge.** Before a slice's branches merge to the story branches, the
repo's automated checks run and a **critic agent** — a fresh agent instance with an adversarial
prompt, never the implementer self-reviewing — reviews the diff against the slice's acceptance
criteria, the PRD, and standing ADRs/patterns. The point is blast-radius control: wave N+1 branches
from the story branch *after* wave N merges, so an unreviewed bad slice would poison everything
built on it and turn the final review into a multi-root-cause debugging swamp. Failures route
straight back to the slice's implementer with the critic's feedback; the worktree and context still
exist, so revision is cheap. Each slice carries a **review budget** (default 3 cycles); exhausting
it opens an escalated gate.

**Story-level review sees what slice critics cannot.** After all slices merge: cross-slice
consistency (duplicate abstractions invented by parallel agents, naming drift), contract
compatibility *across repos* (did service A's change break what service B compiled against; are
changes backward-compatible so the merge order deploys safely), and end-to-end acceptance criteria
from the PRD. A story-review failure goes to the planner to triage — reopen a slice or spawn a small
fix slice. Fix slices are published as Jira subtasks like any other slice, preserving the invariant
that the full slice graph is always rehydratable from Jira.

Merges to a story branch are **serialized** even when implementation was parallel. `blocked-by`
encodes logical dependencies, not file overlap, so conflicts between parallel same-repo slices are
treated as a *normal outcome*: first a rebase step where the slice agent resolves against the
updated story branch; if that fails, an escalated gate. Without Docker, cross-service integration
environments are out of scope for v1 review; contract compatibility checks and per-repo suites carry
that weight, and live integration environments are a headline reason the `Executor` seam exists (
§11).

### 3.4 Publish

Deliberately thin: the MR **is** the release gate, and the approve/merge ritual happens where
engineers already live.

Per affected repo, in dependency order (contracts first): raise a GitLab MR from
`forgelight/story/<STORY-KEY>`, titled as a conventional commit carrying the story key. MR
descriptions are generated from the Jira artifacts — problem statement from the PRD, included slices
with acceptance criteria as checkboxes — and each MR carries its position in the chain ("merge order
2 of 4 — after platform-protos!47"), cross-links to sibling MRs, and, where available, GitLab's
native merge-request dependencies so out-of-order merges are physically blocked. The story and slice
keys in branch names, commits, and MR titles let Jira's native GitLab integration surface the MRs on
the story automatically; ForgeLight leans on that integration rather than building sync.

Knowledge diffs (new or updated ADRs, glossary entries, context-map edges) ride the same pipeline as
a changeset against the knowledge repo, reviewed by humans like any other code (§8). A per-repo
`team-conventions.yaml`, when present, tells the notify side of the gate broker who to inform and
where; v1 ships the file format with the terminal channel as the only consumer.

On completion, the **receipt** (§9) is posted to the Jira story — version 1, marked "pending verify"
where a QA slice exists; it is amended in place (and its structured fields updated) when the verify
phase completes, so each story carries exactly one receipt whose autonomy score is not final until
verify is. Slice worktrees are pruned; story branches are retained until their MRs merge (observed
by polling, §6), leaving room for a future "react to MR feedback" capability (explicitly out of v1
scope, deliberately not designed out).

### 3.5 Verify (event-triggered, post-deploy)

The QA-automation repo participates in the story like any other repo: during the AFK phase, a QA
slice (defaulting to HITL so the QA team reviews and owns agent-generated coverage) generates the
test plan and skeletons directly from the PRD's user stories and the slices' acceptance criteria —
each test annotated with the story key and the criterion it covers, tagged `@pending <STORY-KEY>`.
E2E automation cannot be *verified* without a live environment, so finishing the work waits for
deployment.

When the story's MRs reach the dev environment, the verify phase fires: a QA agent runs the pending
tests against the live environment, iterates until green or until it has isolated a genuine defect —
filed as a **linked defect issue** on the story (not a comment, since the story may already be
terminal; a defect issue can itself be handed back to ForgeLight as a bug story, §15) — strips the
`@pending` tags, and raises the MR on the QA repo — the deferred last link in the story's MR chain.
The v1 trigger is an explicit `forgelight verify <STORY-KEY>`, consistent with the terminal-first
philosophy; the GitLab environments/deployments API is the designed-for upgrade path to automatic
triggering.

---

## 4. Data and state model

The cleanest decision in the design: **Jira is the system of record for the plan; ForgeLight's
internal store records only execution.**

**Jira owns:** the story (human description + appended PRD), the slice graph (subtasks,
`blocked-by`, AFK/HITL tags, repos-touched and contract-change annotations), defects filed by
verify, and the receipt (comment + structured fields). ForgeLight also owns the *status
transitions*: story to in-progress at plan start (the cycle-time clock), subtasks transitioned as
their slices start and merge, story to its terminal state when the last **feature** MR merges — the
deferred QA MR follows during verify and does not hold the story open. Orgs that gate "Done" on QA
verification can map ForgeLight's terminal transition to a pre-done state instead; the mapping to
the org's specific Jira workflow states is declared in config, since no two Jira workflows are
alike. Consequence: the factory can *rehydrate* its full dependency graph from Jira at any time,
which means a teammate reordering or retagging subtasks in Jira is respected, and no
ForgeLight-private plan state can drift from what humans see.

**The internal store owns:** execution state — phase transitions per story, runs (agent, prompt
artifact, iterations, outcome, token cost), workspaces and worktrees, gates and their decisions,
merge attempts. SQLite, single file under `.forgelight/`. The orchestrator is a per-story state
machine over this store and is fully resumable: `forgelight resume` after a crash picks up wherever
each story parked.

**The event log** is an append-only table in the same store. Every phase transition, gate
open/close/decision, run start/stop, merge, escalation, and MR action is an event carrying
timestamps, actor (agent/human/system), cost where applicable, and a `planned | unplanned` tag on
every human touchpoint. Three consumers, one source: the legibility surfaces (§10), the receipts and
value ledger (§9), and channel notifications. The discipline that every component emits complete
events from day one is cheap now and impossible to retrofit honestly later.

**Stored prompt artifacts:** the fully-resolved prompt of every run is persisted (sandcastle
lineage). This serves debugging, audit, and `forgelight show-prompt` (§10).

## 5. Repo registry and roles

`forgelight.yaml` declares the registry: every repo the factory may touch, with clone/remote
details, how to run its checks, and a **role**. Roles drive phase behavior — a far cleaner mechanism
than special-casing, and one that makes future roles (`infra`, `docs-site`) nearly free.

| Role                 | Behavior it drives                                                                                                                                                                            |
|----------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `contracts`          | Changesets ordered first within a slice and first in the MR merge chain; review runs schema/API compatibility checks against dependents; merged contract changes feed context-map derivation. |
| `service` / `client` | Standard participants; distinction informs the planner's decomposition and the review checks applied.                                                                                         |
| `qa-automation`      | Slices default to HITL; verify phase targets it; its tests run against environments rather than in-repo; its MR is deferred to verify.                                                        |
| `knowledge`          | Cloned into every planning workspace; receives knowledge diffs at publish; never receives feature slices.                                                                                     |

Per-repo `team-conventions.yaml` (optional) declares notification routing for that repo's events —
the channel plugins' lookup table.

An **environments** section of the config names environments (dev first), their base URLs, and how
deployments are detected — consumed by verify.

## 6. Branch topology and merge choreography

Uniform across every repo in a story, including QA and knowledge repos:

```
main ──┬──────────────────────────────────────────────────────────▶
       └─ forgelight/story/PAY-1382 ──┬──────────┬─── (MR → main)
                                      ├─ forgelight/slice/PAY-1384  (worktree, agent A)
                                      └─ forgelight/slice/PAY-1386  (worktree, agent B)
```

Rules: story branches are cut from main in each affected repo at *plan* start (so grilling's
documentation updates have a home), with late-discovered repos cut on demand. Slice branches are cut
from the story branch; a slice's workspace holds one worktree per touched repo, all on the slice
branch. A slice merges to the story branches only after passing its review gate. Merges are
serialized per repo; each merge is preceded by a rebase onto the current story branch, performed by
the slice agent, with conflict failure escalating to a gate. Wave N+1 slice branches are cut *after*
wave N has merged, so dependent slices always see their predecessors' work. Slice worktrees are
pruned at publish; story branches live until their MRs merge. Because v1 is serverless, MR merge
state is observed by **polling on demand** — `forgelight status`, `clean`, and `verify` check GitLab
when invoked; nothing assumes push notification until the Forge exists. A `forgelight clean` command
prunes stale workspaces and branches left by crashed runs — worktree lifecycle management (creation,
listing, pruning, crash recovery) is expected to be one of the fiddliest and most load-bearing
components in the codebase.

## 7. Gates and the HITL model

**Gates are state; channels are adapters.** When a transition requires a human, the orchestrator
writes a durable gate record (`awaiting-approval`) and the story parks there — across hours,
restarts, or weeks. Channels are pure delivery: they are told "gate opened, here's the context" and
offer some way to submit a decision back. Delivery and decision are decoupled, so multiple channels
can serve one gate and whichever answers first wins.

```ts
interface Channel {
  name: string;

  notify(event: FactoryEvent): Promise<void>;                  // fire-and-forget
  deliverApprovalRequest(req: ApprovalRequest): Promise<void>; // decision returns via broker
}

broker.submitDecision({
  gateId,
  decision: "approve" | "reject" | "revise",
  feedback? : string,   // "revise" routes back to the responsible agent with this guidance
  actor: string,
});
```

`revise` is the decision that makes HITL useful rather than binary: a human redirects the agent
without taking over.

**Planned gates** are configured: HITL-tagged slices, plus any per-org policy on phase transitions (
`auto | notify | approve`). The plan phase needs no gate machinery — its approvals are woven into
the skills. The publish "gate" is the MR itself.

**Escalated gates** are triggered by surprises: review budget exhausted, rebase conflict unresolved
by the agent, agent stall or timeout, an agent touching repos outside its slice's annotations.
Escalations are first-class events (they feed the autonomy score) and carry the full reasoning
trail — what failed, what was tried, the critic's last feedback — never a bare approve/reject.

The **terminal channel** (reference implementation) has two modes: attached (an interactive prompt
in the running session) and detached (`forgelight approve PAY-1382 --gate review`, plus
`forgelight status` listing parked gates). Both hit the same broker. Slack/Teams/email channels
later are message-with-buttons adapters over identical machinery, routed per
`team-conventions.yaml`.

## 8. The knowledge layer

Two layers, one flywheel.

**Per-repo** (exists today via `grill-with-docs`): `CONTEXT.md` as a pure glossary, `docs/adr/` for
repo-scoped decisions, `CONTEXT-MAP.md` where a repo holds multiple bounded contexts, and
`AGENTS.md` for operational knowledge (defined below). Team-owned; maintained inline during grilling
sessions and by the retro step.

**Org-level**: a dedicated git repo with role `knowledge`, holding four artifact types:

- **Org ADRs** — decisions whose scope crosses repo boundaries. Escalation rule is scope, nothing
  more. The grill skill's three-part bar (hard to reverse; surprising without context; the result of
  a real trade-off) filters what deserves writing down at all.
- **Org glossary** (`ORG-CONTEXT.md`) — the ubiquitous-language layer above per-repo glossaries;
  grilling sessions challenge terminology against both, so two teams cannot silently mean different
  things by "account." The `ORG-` prefix distinguishes it from per-repo `CONTEXT.md` (ADR-0020).
- **Context map** (`ORG-CONTEXT-MAP.md`) — which services own which domains and who talks to whom.
  Distinct from the grill skill's intra-repo `CONTEXT-MAP.md`; same fractal format, org scope.
  Updates are *derived*: every story's contract changes declare new or changed edges between
  services, so the bird's-eye architecture view stays current as a byproduct, with no architect
  maintaining a stale diagram.
- **Pattern registry** — "we solve idempotent consumers this way; reference implementation in
  payments-service." The direct anti-reimplementation weapon, consulted by planning *and* by slice
  agents during implement.

**Why git, with Confluence as projection:** agents consume git natively (the knowledge repo is just
a registry entry in every planning workspace); knowledge is versioned and attributable; and —
decisively — knowledge changes flow through the same MR review as code. That human gate is the
defense against the failure mode that kills org wikis: unreviewed agent-generated content
accumulating until nobody trusts the corpus. Curation bias: update existing entries over creating
near-duplicates. Confluence receives a read-only published projection for human browsing.

**Retrieval is the hard half** ("you didn't know what you didn't know"), and it is solved by
*injection*, not search: plan-phase hydration (§3.1) makes the planner consult the map, ADRs, and
patterns before the first grilling question and surface prior art unprompted; review-phase critics
flag slices that contradict standing ADRs or reinvent a registered pattern. Mechanically: v1 is a
well-structured repo with disciplined front-matter metadata (domains, services, tags) on every
artifact, read and grepped by the **planner** at plan time — slice agents never search. The planner
persists what it finds as each slice's `knowledge-refs` annotation, and the orchestrator injects
exactly those refs by id at implement time (ADR-0008). An index or semantic search is a later
optimization that the v1 front-matter discipline makes possible.

**Operational memory: AGENTS.md.** The layers above capture *architectural and domain* knowledge; a
third kind — operational knowledge ("tests need the DB container up," "run proto codegen before
typecheck") — lives in each repo's `AGENTS.md`, the emerging cross-tool
standard ([agents.md](https://agents.md)), with measured effect: an arXiv study of 124 pull requests
across 10 repositories found agents with an AGENTS.md ran ~29% faster on ~17% fewer output tokens at
comparable completion rates. ForgeLight treats it as a first-class artifact in both directions.
*Consume*: every slice agent reads the nearest `AGENTS.md` in each of its worktrees as part of
standard context assembly. *Maintain*: when a run burns iterations rediscovering an operational
fact, capturing it is the retro step's job (§15) — proposed as a normal MR, so operational memory is
curated, versioned, and slop-gated exactly like the rest of the knowledge layer. The division of
labor is strict: `CONTEXT.md` is the glossary, ADRs are decisions, the pattern registry is reusable
design, `AGENTS.md` is how to *operate* the repo. Content in the wrong file is review feedback.

## 9. The value ledger

ForgeLight's structural advantage over editor-bound tools: it owns the whole lifecycle and sits
inside Jira, so outcomes are *attributable*. ROI reporting is not a feature bolted on; it is a
projection over the event log, and the customer's own Jira history provides the baseline — same
teams, same codebase, their own data. No vendor benchmarks, ever.

**Metrics** (the only currencies that survive a budget meeting):

- **Cycle time** — Jira in-progress → the story's terminal Jira status, on *both* sides of the
  comparison: ForgeLight transitions the story to terminal when the last feature MR merges (§4), and
  the historical baseline uses the same status transitions from the org's pre-ForgeLight stories.
  Identical endpoints, or the comparison tilts in ForgeLight's favor — the exact accusation the
  ledger exists to deflect. (The deferred QA MR is excluded from the endpoint, since verify waits on
  the org's deploy cadence, not the factory.)
- **Human attention per story** — the headline number: grilling-session duration + gate decision
  time + time in HITL slices + **MR review time approximated from the GitLab API** (first-reviewer
  activity to merge, per MR). Elapsed time can be an overnight AFK run that cost nobody anything;
  attention is what matters — and it must include the publish phase's human cost, since "the MR is
  the gate" is the design. Where GitLab data is too coarse, the receipt labels the figure "excludes
  MR review" rather than silently undercounting.
- **Cost per story** — metered agent compute spend, enabling sentences like "$42 of compute vs. a
  loaded engineer-day."
- **Throughput** — stories and slices shipped per team per sprint.
- **Quality block** (pre-empts "fast but garbage"): defect escape rate vs. baseline, automation
  coverage added per story, review-cycle counts.
- **Knowledge reuse** — pattern-registry hits and prior-ADR surfacings; estimated duplicate-research
  days avoided.

**Receipts.** Every story gets a factory receipt posted to Jira: human-readable comment panel plus
structured fields — labels (`forgelight-green`) in v1, custom fields (autonomy score, attention
hours, compute cost, escalation count) as a documented enterprise setup step (§14, #7). The receipt
is posted at publish and amended in place when verify completes (§3.4); verify-phase escalations
count against the final autonomy score. The structured fields are the quiet superpower — leaders
build native Jira dashboards and JQL over factory performance with zero ForgeLight reporting UI, and
the quarterly roll-up reads the same fields.

**The autonomy score (RAG).** Measures *autonomy as promised*: did the AFK stretches stay AFK? Every
human touchpoint in the event log is tagged `planned` (configured gate, HITL slice) or `unplanned` (
escalations: review budget exhausted, unresolved conflict, stall, timeout, out-of-scope writes). *
*Planned touchpoints never affect the score** — by construction, so there is no incentive to strip
safety gates to chase green.

- **Green** — zero unplanned touchpoints. Fully AFK as planned.
- **Amber** — unplanned escalation(s) occurred; the factory recovered.
- **Red** — stalled or abandoned; needed human rescue.

The badge always ships with its reasons ("amber: merge conflict between PAY-1384/PAY-1386 in
checkout-service, +47 min attention") — a bare RAG is vanity; a reasoned one is a
process-improvement signal. Recurring amber causes diagnose the factory's inputs: parallel-slice
conflicts implicate decomposition granularity or wave scheduling; review-budget exhaustion in one
repo implicates flaky tests or a missing registry pattern; phase-specific stalls implicate a prompt.
Presentation tone is a config knob (`receipt.style: playful | sober` — weather iconography vs. a
plain badge); the data is identical. Score weighting is resolved in ADR-0012 (blunt boundary;
severity lives in the structured fields, not the RAG).

**Aggregation.** `forgelight report --quarter Q2` renders the roll-up from the event log; the
Confluence adapter publishes it. The flagship chart is **autonomy rate over time** — the percentage
of stories shipping green, trending upward as the knowledge layer compounds and teams tune gates: "
the factory is learning your organization" is the renewal argument no per-story metric makes.
Because the event log is complete from the first story, a pilot customer's proof-of-value report
exists by the end of the pilot.

**Principles (non-negotiable):** no vanity metrics (no lines of code, no "% written by AI");
baselines are always the customer's own history; **measure the factory, not the people** — no
individual-engineer leaderboards, ever. Honest ambers and reds build more trust than a wall of
suspicious green.

## 10. Legibility (glass box over black box)

Not an education feature track — a core property the tool needs anyway, for meaningful gates,
enterprise auditability, and debugging. Engineers learning agent concepts by osmosis is the free
side effect.

- **`forgelight watch <STORY-KEY>`** — human-readable narration streamed from the event log: "Slice
  agent for PAY-1384 starting. Assembling context: the subtask, the PRD's implementation decisions,
  CONTEXT.md, the idempotent-consumer pattern. Iteration 1 of 5."
- **`forgelight show-prompt <run-id>`** — the stored, fully-resolved prompt of any run. Engineers
  reviewing an MR can read the exact instructions that produced it: the best prompt-engineering
  curriculum available, at zero feature cost.
- **Reasoned gates** — every gate request carries its trail (what failed, what was tried, the
  critic's feedback), never bare approve/reject buttons.
- **`--narrate`** — a verbosity level where the first occurrence of a concept in a session gets one
  explanatory clause ("compacting context — the conversation outgrew the agent's window, so it
  summarized older turns"), then never again. One flag, not a curriculum.

The plan phase doubles as the trust-repair mechanism for agent-skeptical engineers: their first
experience is an agent interrogating *their* domain rigorously — catching contradictions against
ADRs they forgot existed — which is the "oh, these got good" moment, by design.

## 11. Architecture

Java 25 (LTS) with Spring Shell. A programmatic API with a thin CLI over it; virtual threads carry
the blocking-I/O-heavy orchestration (concurrent agent subprocesses, git, Jira/GitLab calls). Claude
Code is the first agent backend, driven via the `claude` CLI as a subprocess (no first-party Java
Agent SDK exists; the CLI exposes the full harness — hooks, permission modes, skills, model routing,
usage/cost — so this is capability-complete, see ADR-0005). The local-process executor is the
first (only, in v1) execution backend. GraalVM native-image produces the distributable `forgelight`
binary.

```
src/
├── core/
│   ├── state/          SQLite store: stories, runs, gates, workspaces; append-only event log
│   └── orchestrator/   per-story phase state machine; resumable
├── registry/           forgelight.yaml loading; repo roles; environments; team conventions
├── workspace/          multi-repo worktree lifecycle: create, prune, crash recovery
├── phases/
│   ├── plan/           skill-chain session (grill → prd → issues); knowledge hydration
│   ├── implement/      AFK planner, wave scheduler, slice agents, merge choreography
│   ├── review/         slice critics, story review, contract compatibility, budgets
│   ├── publish/        MR chain, receipts, knowledge diffs, cleanup
│   └── verify/         pending-test execution against environments; defect filing
├── gates/              broker + channel plugin API
│   └── channels/terminal
├── agent/              AgentRunner interface; claude-code backend; sandcastle-style inner loop
├── executor/           local-process backend (Docker later, same interface)
├── adapters/
│   ├── scm/gitlab      MRs, dependencies, deployments API
│   ├── tracker/jira    stories, subtasks, custom fields, comments, baseline reads
│   ├── docs/confluence knowledge + report projections
│   └── knowledge/      org knowledge repo conventions, front-matter, derivation
├── ledger/             event-log projections: receipts, autonomy scoring, reports
└── cli/                init, run, status, watch, logs, approve, resume, verify, report, show-prompt, clean
```

**The seams** — interfaces deliberately held open from day one, each with exactly one v1
implementation: `Tracker` (Jira), `Scm` (GitLab), `Docs` (Confluence), `Channel` (terminal),
`AgentRunner` (Claude Code; must return token counts and cost per run, and accepts a **model
parameter per role** — the config schema supports routing critics, narration, and retro agents to a
fast inexpensive model while implementers and the story review use the frontier model, even though
v1 may ship with one model hardcoded; per-role routing is the FinOps lever that makes the receipt's
dollar figure impressive), `Executor` (local process; Docker is a future second implementation,
slotting in without rework because the contract is `execute(workspaceDir, invocation, env)` and all
agent *state and configuration* — including the `PreToolUse` and `commit-msg` hooks — is
workspace-local, a discipline held from M0 so a bind-mounted workspace carries everything;
network/registry access is per-executor static config, ADR-0024), `KnowledgeStore` (git-native),
`Environments` (config-declared dev). Phases themselves are a configurable lifecycle rather than
hardcoded — verify is the first event-triggered phase, and it will not be the last (§15).

## 12. Multi-team operation: the Forge (future)

ForgeLight v1 is deliberately single-player: the orchestrator, store, and gate broker run on one
engineer's machine. The org-scale evolution — **the Forge** — is a centrally hosted factory that
developers push stories to. It is an evolution, not a rewrite, because the v1 runtime was designed
as if the process could die at any moment: the resumable state machine, durable gate records, and
detached-mode approvals are already most of what a server requires.

**Target shape.** The Forge hosts the orchestrator, the state store and event log, the gate broker,
and the agent runners (on shared, isolated infrastructure — this is where the Docker `Executor`
stops being optional). `forgelight <STORY-KEY>` becomes a thin client with a sharp division of
labor: phase 1 runs *at the developer's terminal*, because grilling is interactive and belongs with
the human; on completion the client pushes the story — PRD, slice graph, session transcript — to the
Forge, which owns all AFK phases. Engineers attach and detach from anywhere (`watch`, `status`,
`approve` against the Forge's API), laptops close with impunity, and always-on channels (
Slack/Teams) become natural because the broker never sleeps.

**Cross-team collision awareness.** The single most important capability unlocked by centralization:
the Forge sees every in-flight story across every team. That visibility is applied at two moments.
*Advisory, at plan time*: hydration includes in-flight stories touching the repos in scope, so the
grilling session opens with "team payments has an active story against `platform-protos`" while
changing course is still cheap. *Enforcement, at merge time*: contract-repo MR chains are rebased
and compatibility-rechecked against the repo's *current* state before merging, and a genuine
collision opens an escalated HITL gate routed to both affected teams via their
`team-conventions.yaml`. The default posture is optimistic (detect and escalate) rather than
pessimistic locking of shared repos — backward-compatibility discipline and contracts-first ordering
make most concurrent work safe, and locking is held in reserve, scoped per-repo, if a measured
class-3-escape rate demands it (ADR-0025).

**What scales without the Forge.** Worth stating: the data model is already multi-team. Jira as the
plan record means no ForgeLight-private planning state to centralize; receipts as custom fields make
org-wide dashboards plain JQL; the knowledge repo scales through MR review; the registry's roles and
per-repo conventions give team-level config without central coordination. The Forge centralizes the
*runtime*, not the records.

**Governance (the human kind).** Org-scale operation needs owners, not just software: an
architecture guild owning org-ADR review so the knowledge repo doesn't bottleneck; a glossary that
*maps* bounded contexts rather than flattening them ("account" may legitimately differ between
billing and identity — the org glossary documents the mapping, never enforces one vocabulary); real
QA capacity behind the QA HITL gates; and a platform team owning the registry, credentials, and
Forge operations. The adoption path follows from this: one pilot team on v1 → platform team takes
ownership → expansion, with the pilot's value report as the internal sales artifact.

## 13. Milestones

Each milestone ships something usable on its own. The **two-repo fixture** built in M1 — a toy
contracts repo plus one service — is permanent: it is the factory's own integration test bed, and "
the fixture story ships green, unattended, end to end" is the north-star regression for every
release.

|        | Milestone                  | Contents                                                                                                                                                                                                                                                                                         |
|--------|----------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| **M0** | Scaffolding                | Registry + config loading; SQLite store + event log; multi-repo worktree manager with crash recovery; CLI skeleton; Jira + GitLab adapter stubs.                                                                                                                                                 |
| **M1** | Walking skeleton           | One story end-to-end on the two-repo fixture: plan (skill chain + Jira writes) → single sequential slice → critic review → MRs raised. Terminal gates in attached and detached modes. Resumability.                                                                                              |
| **M2** | Real orchestration         | Wave scheduling and parallel slices; multi-repo slice workspaces; `AGENTS.md` consumed in context assembly; serialized merges with rebase-agent conflict handling; review budgets and escalated gates; `watch` / `show-prompt` / `status`.                                                       |
| **M3** | Distributed-systems payoff | Contract-role behaviors: compatibility checks in review, contracts-first enforcement in scheduling and MR chains; GitLab MR dependencies; `to-issues` repo/contract annotations.                                                                                                                 |
| **M4** | Knowledge + ledger v1      | Org knowledge repo conventions + plan-phase hydration + knowledge diffs through publish; post-story retro step proposing `AGENTS.md` and pattern-registry updates as MRs; receipts with autonomy scoring posted to Jira (comment + labels; custom fields where configured); `forgelight report`. |
| **M5** | Verify phase               | QA-role behaviors; pending-test generation in AFK phase; `forgelight verify` against a configured dev environment; defect filing; deferred QA MR.                                                                                                                                                |
| **M6** | Opening the seams          | Slack/Teams channels via `team-conventions.yaml` routing; Confluence projections (knowledge + quarterly report); Docker `Executor`; GitLab deployment-webhook trigger for verify.                                                                                                                |
| **M7** | The Forge                  | Hosted orchestrator + API; thin-client mode (local grilling, push to Forge); in-flight story registry with plan-time advisories and merge-time collision gates; multi-tenant identity and per-team credential scoping.                                                                           |

## 14. Decision log

Decisions flagged during design. Most were resolved in a grilling pass and now
carry an ADR in `docs/adr/`; the **Status** column points to it. Genuinely-open
items remain marked **OPEN**.

| #  | Question                                                                         | Status                                                                                                                                                                                            |
|----|----------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 1  | **Multi-repo CONTEXT placement** — master org map vs. pointers to per-repo maps? | **RESOLVED → ADR-0020.** Master org map in the knowledge repo with `ORG-` prefixed filenames; per-repo files stay team-owned.                                                                     |
| 2  | **Squash vs. preserve at publish**                                               | **RESOLVED → ADR-0016.** Per-repo config; default preserve.                                                                                                                                       |
| 3  | **Conflict escalation policy** — rebase attempts before the gate.                | **RESOLVED → ADR-0007** (rebase-agent then escalated gate); human resolves in-worktree, then `forgelight resume`.                                                                                 |
| 4  | **Verify triggering** — manual vs. webhook vs. polling.                          | **RESOLVED → ADR-0017.** Manual in M5; webhook in M6; designed as an event source either way.                                                                                                     |
| 5  | **Autonomy score weighting**                                                     | **RESOLVED → ADR-0012.** Blunt boundary (green = zero unplanned), severity in fields, story-level.                                                                                                |
| 6  | **Wrap vs. fork the Pocock skills**                                              | **RESOLVED → ADR-0027.** Wrap + template extension; ForgeLight injects context and extends the issue template.                                                                                    |
| 7  | **Jira write surface**                                                           | **RESOLVED → ADR-0001.** Issue links + labels + description block; custom fields as opt-in upgrade.                                                                                               |
| 8  | **Secrets and credentials for agents**                                           | **RESOLVED → ADR-0010** (two axes: Anthropic key in every agent via a spend-limited key; third-party tokens orchestrator-only). A deeper enterprise threat-model pass remains **OPEN** pre-pilot. |
| 9  | **Concurrency limits and cost ceiling**                                          | **RESOLVED → ADR-0009.** Global + per-story semaphores; cost ceiling = graceful scheduling stop.                                                                                                  |
| 10 | **Repos-touched annotation accuracy / undeclared repo**                          | **RESOLVED → ADR-0022.** Out-of-scope-write escalated gate; approve = atomic worktree+annotation+allowlist+resume.                                                                                |
| 11 | **Forge client/server split**                                                    | **OPEN** (M7). Leaning local-first grilling; push PRD, slice graph, transcript at handoff.                                                                                                        |
| 12 | **In-flight collision mechanism**                                                | **RESOLVED → ADR-0025.** Optimistic with a defined class-3-escape trigger for scoped locking.                                                                                                     |
| 13 | **Knowledge governance** (people, not code)                                      | **OPEN** (governance). Leaning: architecture guild owns org-ADR review; glossary maps bounded contexts, never flattens them.                                                                      |
| 14 | **Forge multi-tenancy and auth**                                                 | **OPEN** (M7). Needs a full design pass before M7. SSO-backed identity; gate rights follow tracker permissions.                                                                                   |
| 15 | **Scope discovery and knowledge cold start**                                     | **OPEN** (partial). v1 uses `--repos` + grilling; a one-time `forgelight bootstrap` seeding the context map is unscheduled.                                                                       |
| 16 | **HITL checkpoint placement**                                                    | **RESOLVED → ADR-0028.** Fixed two checkpoints (plan-of-attack pre-code, pre-merge after the critic).                                                                                             |
| 17 | **Verify environment contention**                                                | **RESOLVED → ADR-0017.** Reproducibility discriminator + `environment-suspect`; cross-story interference contained by human triage; ephemeral envs post-Docker.                                   |
| 18 | **Retro step scope and cadence**                                                 | **RESOLVED → ADR-0021.** Per-story, high-precision; `AGENTS.md` + patterns only until the eval corpus exists.                                                                                     |
| 19 | **Tournament mode triggers and judging**                                         | **RESOLVED → ADR-0029.** Planner-flagged + manual; pick-a-winner; best-of-3 with a frontier judge distinct from the critic.                                                                       |

## 15. Horizons

Directions that are designed-for but deliberately unscheduled — named here so future work lands in
existing seams instead of surprising the architecture. One rejected idea is recorded too, because
knowing what we chose *not* to build is knowledge worth keeping.

**The retro step (factory self-improvement).** The autonomy score diagnoses the factory's inputs (
§9); the retro step closes that loop. After a story completes, a retro agent (cheap model) reads the
event log — escalations, burned iterations, review-cycle causes — and proposes remedies *as MRs*: an
`AGENTS.md` operational entry ("integration tests require the DB container"), a pattern-registry
candidate distilled from a slice, a prompt adjustment to a phase. Humans approve through normal MR
review, so self-improvement is slop-gated like every other knowledge write. This is the difference
between a factory that reports its problems and one that heals itself; v1 lands in M4 with the
narrowest scope (AGENTS.md + pattern proposals only — prompt changes wait for the eval corpus
below).

**Failed runs as an eval corpus.** Every red and amber story is a captured reproduction: the
prompts, the context, the event trail. Curated into an eval suite alongside the two-repo fixture,
they turn prompt and skill changes from vibes into regression-tested engineering — "this prompt
tweak fixes PAY-1382's stall without breaking the twelve previously-green cases." The fixture is the
north star; the corpus is the test suite that grows from production scar tissue.

**Tournament mode (best-of-N slices).** For slices the planner flags as high-risk (a
*difficulty/uncertainty* signal, distinct from the *sensitivity* signal that drives HITL — the two
are orthogonal and stackable), run N parallel implementations in separate worktrees and let a *
*judge** agent pick the winner against the acceptance criteria (pick-a-winner in v1; synthesis is
harder to trust). The judge is a comparative pre-step; the winner then enters the normal
critic-gated flow. The worktree machinery makes this nearly free to build; it is a per-slice
cost-vs-quality knob (`strategy: best-of-3`) and a natural use of per-role model routing — N cheap
implementers, one frontier judge, or vice versa. Resolved in ADR-0029.

**Non-feature lifecycles.** Phases are configurable (§11), and feature stories are only the first
profile. A *bug* story wants a repro-first lifecycle (diagnose → fix slice → review → publish — the
`diagnose` and `triage` skills in the same family as the plan-phase skills are the natural front
end, and no PRD is needed). A *maintenance* story type (dependency upgrades, security patches) wants
scheduling — a cron'd story the factory opens for itself, which is also the first time ForgeLight
creates Jira issues rather than consuming them. Each profile is a phase configuration plus a skill
chain, not new architecture.

**Consumer-driven contracts as the rigorous contract spine.** v1 treats a "contract" as an OpenAPI
spec checked with `oasdiff`, and derives context-map edges coarsely from per-slice annotation
co-occurrence (ADR-0014). The designed-for upgrade is consumer-driven contracts (Pact / Spring Cloud
Contract): the contract artifact *is* a directed producer→consumer edge, it is transport-agnostic (
message pacts cover Kafka, SQS, and other async transports — "contract" stops meaning "
HTTP/OpenAPI"), provider-verification is a sharper compatibility check than a blanket spec diff (it
breaks only on changes a *real declared consumer* cares about), and the Pact Broker *is* the context
map (the provider↔consumer graph projected, not derived). Agents authoring the CDC tests between
producer and consumer is the contracts-as-coordination-spine conviction in its strongest form. It
needs no new architecture — another contract format plus another configured compatibility command
under the delegate-the-check seam (ADR-0003), plus broker projection as a second map-derivation
source. Kept out of v1 because CDC is a heavyweight org practice ForgeLight cannot assume; where a
customer lacks it, the factory *introducing* it (writing the first pacts) is a latent "leaves the
org smarter" capability to gate carefully.

**Phase 6: the MR feedback loop.** Reacting to reviewer comments on raised MRs — re-opening the
relevant slice, applying the requested change, pushing to the same MR — is where the integrated
platforms are heading and the most likely first feature request from real users. The design already
leaves room: story branches survive until merge, and verify proves the event-triggered phase
pattern. It stays out of scope until the publish phase has earned trust, because an agent
force-pushing to an MR under human review is a trust-sensitive moment that deserves its own design
pass.

**Rejected: living specs.** The idea (circulating in spec-driven-development tooling) of agents
updating the PRD as they work is deliberately not adopted: the PRD's authority comes from a human
having approved it, and agent mutation mid-flight erodes the plan gate. ForgeLight's version is
drift *detection*, not drift acceptance — story review flags divergence between the PRD and what was
built, and a human blesses the reconciliation. If this rejection is ever revisited, it should be
revisited as an ADR.