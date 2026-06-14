# Knowledge retrieval is plan-time curation, not implement-time search

"Slice agents receive, never search" does not dissolve the retrieval problem —
something must still select which ADRs are relevant and which pattern-registry
entries apply before injection. v1 resolves this by making the **planner the
retriever, at plan time**, and persisting what it finds.

- During `to-issues`, each slice gets a **`knowledge-refs`** annotation (ADR ids,
  pattern ids) — the curated set the planner surfaced during plan-phase
  hydration (§3.1). This extends the slice-annotation schema stored in the Jira
  description block ([[0001-jira-plan-storage-without-custom-fields]]).
- At implement time the orchestrator injects **exactly those refs, by id** — no
  relevance-guessing, no semantic index, no grep.

## Why plan-time

Retrieval happens once, by the actor that *can* search — the planner:
interactive, frontier model, human-in-the-loop, with the full grilling context.
That is the right place for fuzzy relevance judgment. The slice agent then
receives a deterministic, human-blessed set by id, so there is no silent-miss
risk (a relevant-but-untagged ADR never reaching an agent that cannot search —
the exact failure the knowledge layer exists to prevent).

## Decision

- Spine only for v1: curated `knowledge-refs` is the entire mechanism.
- The front-matter tag-match backstop at implement time is **deliberately
  excluded** — it partially reintroduces the silent-miss risk and is a later
  optimization at best.
- §8's "grepped by agents" is corrected to mean the **planner** at plan time;
  slice agents in implement strictly receive.
