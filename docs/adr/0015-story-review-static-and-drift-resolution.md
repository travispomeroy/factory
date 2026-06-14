# Story-level review is static/emergent; drift resolves two ways, both human-gated

## Static review vs. dynamic verify (the boundary the design omitted)

**Story review is static.** A reviewer agent reading the assembled
`story-branch...main` diff can reason about whether code *plausibly* satisfies a
criterion; it **cannot** confirm the feature works end-to-end without running it.
That is the **verify** phase's job (QA agent vs. a live env). Story review must
never claim runtime verification — it *statically audits*, it does not *verify*.

- **Story review = static emergent-problem review** — catches what slice critics
  structurally cannot (each saw one slice in isolation): cross-slice duplication,
  terminology drift, cross-repo contract breaks, and a static acceptance audit.
- **Verify = dynamic confirmation** — "does it actually work."

## What story review receives (never searches)

Orchestrator-assembled: the full PRD + all acceptance criteria; the cumulative
`story-branch...main` diff **per repo**; the relevant **`CONTEXT.md` glossaries**
(terminology drift is drift against the ubiquitous language — undetectable
without the glossary); and the cross-repo contract-compat results. Frontier
model, once per story.

**Static acceptance audit, concretely:** map each PRD criterion → implementing
code; flag any criterion with **no corresponding implementation** ("PRD promised
Z; nothing implements Z"). Achievable even though "does Z work" waits for verify.

## Duplicate-abstraction detection is a backstop, not the primary defense

Semantic-duplication detection across a large diff is imperfect LLM judgment. The
*primary* prevention is upstream: plan-time pattern injection
([[0008-plan-time-knowledge-curation]]) — if both parallel agents had been
pointed at a registered pattern, neither would have rolled its own. Story review
is the safety net for what slipped past the registry; expectations set
accordingly.

## Drift resolution — two outcomes, both human-gated

Operationalizes "drift detection, not drift acceptance" (§15):

1. **Build was wrong** → planner spawns a **fix slice** (a real Jira subtask,
   preserving rehydration). Factory self-heals.
2. **PRD was wrong/outdated** → the flag goes to a **human who blesses a PRD
   reconciliation**. The agent may *propose* the edit; a **human approves** it.
   That approval preserves the plan gate's authority. The agent **never silently
   mutates the PRD** — this is the whole reason living specs were rejected.
