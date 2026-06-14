# Attention is a ForgeLight-side absolute; cycle time carries the baseline

The value ledger (§9) splits metrics by what is **honestly comparable to the
customer's own history**, to protect the principle that baselines are never
fabricated.

## The problem

"Human attention per story" (grilling + gate decisions + HITL-slice time +
MR-review proxy) is **unmeasurable for pre-ForgeLight baseline stories**: those
had no grilling, gates, or HITL slices — the human attention *was* the entire
implementation, leaving no timestamp trail in Jira/GitLab. Presenting attention
as "X% less than before" would compare a measured number to a fabricated one —
the exact accusation the ledger exists to deflect.

## Decision

- **Cycle time is the rigorous baseline comparison.** Symmetric, identical Jira
  status-transition endpoints on both sides (§4). It is also a **DORA metric** —
  industry-standard and already understood by leadership and finance — so its
  credibility is inherited, not invented. This is where "faster than your own
  history" lives.
- **Attention per story is a ForgeLight-side absolute**, presented against a
  *generic loaded-engineer-day reference* ("$42 compute + 47 min attention vs. a
  loaded engineer-day"), the same framing §9 uses for cost-per-story — **never**
  as a baseline delta.
- **Quality block** (defect escape rate, coverage added) stays a symmetric
  baseline comparison.

## The MR-review proxy's real role

It is the **smallest** component of ForgeLight attention (grilling + gates + HITL
dominate), so its imprecision barely moves the headline. Its value is
**intellectual honesty** — "the MR is the gate, so MR review is real attention we
count" — not precision. The "excludes MR review" label is a candor feature, not a
hole.

## Claim structure

- Cycle time → "faster than your own baseline" (rigorous, symmetric, DORA).
- Attention + cost → "what the factory cost you" (honest absolute, no fake
  baseline).
