# Agent credentials: two separate axes

Credentials for the factory fall on two distinct axes with two distinct homes.
Conflating them (as decision #8's framing risks) obscures the design.

## Axis 1 — Anthropic auth (to run the model itself)

Every `claude` subprocess — planner, slice implementer, critic, QA — **must**
have Anthropic auth to run at all: `ANTHROPIC_API_KEY` in its environment (or a
logged-in session token / Bedrock / Vertex creds). Non-negotiable; injected into
every agent process.

Because this key spends money and lives in a bash-capable agent's environment
pre-Docker (an agent could read or abuse it — one more thing the future Docker
sandbox closes), v1 mitigates by **injecting a spend-limited, workspace-scoped
Anthropic key**, not an unlimited root key. The financial blast radius is then
doubly bounded: by that key's own budget **and** by the per-story cost ceiling
([[0009-cost-ceiling-and-concurrency]]). A runaway/abused agent burns at most
min(key budget, story ceiling) — a number the operator sets.

## Axis 2 — third-party service tokens (Jira, GitLab, Confluence, git push)

These live **only in the orchestrator's adapter layer (the five seams)** and are
**never** injected into an agent subprocess. The orchestrator does all privileged
external I/O on the agent's behalf: it reads the Jira story and injects it as
context, persists the PRD/subtasks via the `Tracker` adapter, raises MRs via the
`Scm` adapter, etc. The LLM produces content (PRD, code, review verdict, test
result); the orchestrator performs the authenticated writes. This extends
"agents receive, never search" — agents don't call external systems; the
orchestrator calls them and injects results.

Narrow exceptions, scoped to the job and never including system-of-record write
tokens:

- **Slice implementer:** a build-scoped, read-only package-registry token *only*
  when a repo's checks pull private dependencies.
- **QA / verify agent:** scoped environment test creds + base URL via the
  `Environments` seam.
- **Research (if a live-research agent is ever added):** read-only web/docs
  access only.

## Net posture

Every agent gets the Anthropic key (axis 1, a limited key bounded by the cost
ceiling). Almost no agent gets any third-party token (axis 2); the high-value
write credentials stay confined to the orchestrator's adapters.
