# Forge contract-repo collisions: optimistic, with a defined class-3 locking trigger

Resolves #12. Two teams concurrently changing the same contract produce three
collision classes, each caught at a different point — none requiring pessimistic
locking by default.

## Per-class catch points

1. **Textual conflict** (same lines edited) → rebase-agent, else escalated gate.
   Caught at merge ([[0007-wave-scheduling-parallel-by-default]]).
2. **Semantic incompatibility** (removed field a dependent needs; conflicting
   definitions) → compat recheck (`oasdiff`/CDC) on the rebased MR → **escalated
   gate routed to both teams**. Caught at merge.
3. **Silent logical collision** (both individually compat-pass, but together the
   contract is wrong) → caught by **(a) plan-time advisory** (the Forge surfaces
   "team A has an in-flight story touching settlements" at the start of B's
   grilling, preventing divergence while change is cheap) **+ (b) human contract
   MR review** (the gate that defends the knowledge corpus also defends the
   contract). Prevention + backstop, not locking.

Merge-time enforcement reuses the publish seam — native MR dependencies /
portable CI-check ([[0016-publish-mr-gate-and-merge-order-enforcement]]) extended
cross-team — not a new mechanism. Locking would help only class 3, at the cost of
serializing all work on shared contract repos (which everyone touches), so it is
held in reserve.

## The class-3-escape trigger (when to reconsider locking)

**Measurement.** Add `concurrent-contract-collision` as a defect root-cause
category. A class-3 escape = a filed defect whose triage attributes it to two
independently-merged contract changes to the same contract repo, from different
concurrent stories, that individually passed compat but together produced an
incorrect contract. The Forge knows in-flight overlap, so it can **auto-flag
candidate** class-3 defects (the defect's contract was touched by ≥2 concurrent
stories) for triage confirmation.

**Trigger (tunable starting threshold).** Per shared contract repo, on a rolling
quarter: if a single repo accumulates **≥3 confirmed class-3 escapes**, **or**
class-3 escapes exceed **~5% of that repo's concurrent-story merges**, open an
architecture-guild review to consider **scoped pessimistic locking for that
specific repo** — never factory-wide. Only the proven-contested repo pays the
throughput cost; everywhere else stays optimistic. Thresholds are tuned once the
ledger has baseline data, consistent with the "tune with real data" posture.
