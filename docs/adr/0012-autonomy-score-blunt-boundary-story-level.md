# Autonomy score: blunt boundary, severity in the fields, graded per story

Resolves decision #5.

## The RAG boundary stays blunt — on purpose

- **Green** = zero unplanned touchpoints (the AFK promise kept perfectly).
- **Amber** = ≥1 unplanned escalation, but the factory recovered.
- **Red** = stalled / abandoned / needed human rescue (includes the cost-ceiling
  hard-stop, [[0009-cost-ceiling-and-concurrency]]).

The green/amber boundary **must** sit at zero-vs-any. Introducing a severity
threshold that let "one small escalation" still score green would create exactly
the incentive the design exists to kill — pressure to reclassify or strip
escalations to chase green. Green's integrity is the mechanism, so the bluntness
is load-bearing, not crudeness to be fixed later.

## Severity lives in the structured fields and reasons, not the RAG

The nuance between "amber, 1 escalation, +6 min" and "amber, 5 escalations,
+90 min" belongs in the escalation **count** and **attention-minutes** structured
fields (already on the receipt, §9) and the human-readable **reasons** — a
dashboard ranks ambers by those without muddying the RAG. This gives nuance for
free without weakening green.

## Graded per story, with slice-level reasons

Story-level is forced: the receipt and the AFK promise are per-story, there is no
per-slice receipt, and the flagship "% of stories shipping green over time" chart
requires a story-level grade. Reasons cite slice-level causes.

## Consequence (intentional)

A story with many **planned** HITL gates can still score **green** — planned
touchpoints never affect the score (the invariant). Green does not mean "the
human wasn't involved"; it means "the human was involved exactly as planned and
no more." Confirmed correct.

This makes #5 closer to resolved than open: the boundary is fixed at zero; any
future weighting *within* amber is what was deferred, and the structured fields
make it unnecessary.
