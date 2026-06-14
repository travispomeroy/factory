# ForgeLight — Elevator Pitches

## The one-liner

ForgeLight is an autonomous software factory: an engineer hands it a Jira ticket and walks away; it comes back with finished, reviewed code changes across every system the feature touches — and it grades itself on how little it had to bother a human.

---

## For Mom (business, born 1960)

You know how when a company wants to build a new feature in their software, a team of expensive engineers has to sit down for days and do it by hand? ForgeLight is like hiring a tireless digital crew that does most of that work overnight, on its own.

A manager writes down what they want — one task ticket — and goes home. By morning, the work is done and packaged up, ready for a human to give a final thumbs-up. The clever part: it keeps an honest scorecard of every time it *had* to wake someone up for help, so you can actually see how much human time it saved and what it cost. No exaggerating, no fuzzy math — it measures itself against the company's own past performance.

Think of it as the difference between a power tool that helps one carpenter work faster, versus a whole automated workshop that builds the cabinet while the carpenter is asleep — and leaves a receipt showing exactly what it saved you.

---

## For a CTO (large tech org)

Most AI coding tools optimize the inner loop — one engineer, one editor, faster keystrokes. ForgeLight owns the *outer* loop: the whole delivery lifecycle of a story, from "ticket assigned" to "dependency-ordered MRs raised across every affected repo." It treats the distributed-systems case as first-class — a real feature is a vertical slice through a contract, two services, a client, and test automation, and it plans/implements/publishes that as one coordinated unit with contracts as the coordination spine.

Five phases: an attached, human-collaborative **planning** session (interrogates the spec against your existing ADRs and glossary), then AFK **implement / review / publish** with parallel "wave" scheduling, adversarial critic agents gating every merge, and serialized rebase-merges. Humans appear only where *configured* — and the killer governance feature is the **autonomy score**: every human touchpoint is tagged planned vs. unplanned, and only *unplanned* escalations hurt the grade. That removes the incentive to strip safety gates to look good.

The ROI story is structurally honest, which is why it survives a budget meeting: Jira is the system of record, so every metric is a projection over an append-only event log, baselined against *your own* historical cycle time — never vendor benchmarks. It's single-player v1 (runs on a laptop, Claude Code via CLI, GitLab + Jira + Confluence), but the runtime was built crash-resumable from day one specifically so the hosted multi-tenant version — "the Forge," with cross-team collision detection on shared contracts — is an evolution, not a rewrite. Every seam is an interface with one v1 impl, so Docker isolation and other backends slot in clean.

---

## For a retired computer scientist (intellectually curious, not current on trends)

Imagine an orchestration system that manages an LLM-based coding agent the way a build system manages a compiler — except the "work units" are whole features and the agent is non-deterministic, so the entire architecture is about *containing and measuring* that.

A "story" is one ticket; it's decomposed into "slices" — thin vertical tracer-bullets, each a complete path through every layer it touches. Slices form a dependency DAG; independent ones run in parallel "waves," each agent isolated in its own git worktree (so concurrent agents never stomp each other's working tree). The control flow is a per-story state machine over an **append-only event log** — that log is the single source of truth for everything: progress narration, the cost ledger, and crash recovery. The whole thing is designed to be killed and resumed at any point, which is an old, sound principle: durable state, idempotent restart.

Two ideas would interest you most. First, the **separation of record from runtime**: the *plan* lives entirely in the issue tracker (Jira), and the local database stores only *execution* state — so the dependency graph can always be rehydrated from the canonical source, and nothing can silently drift. Second, **trust through legibility**: it's a glass box, not a black box. Every prompt sent to the agent is stored and inspectable; every place a human is asked to intervene comes with the full reasoning trail. And it grades its own autonomy honestly — it distinguishes interruptions it *planned for* from ones that were *surprises*, and only counts the surprises against itself. That's a feedback loop in the cybernetic sense: the score diagnoses its own inputs, and a "retro" step proposes fixes to its own instructions.
