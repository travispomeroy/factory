# AFK/HITL tagging is owned by the to-issues skill; ForgeLight wraps, not re-implements

The `to-issues` skill (in-repo) already produces slices **tagged HITL/AFK with a
default-AFK bias** ("Prefer AFK over HITL where possible") and **quizzes the human
for confirmation** in its step 4 ("Are the correct slices marked as HITL and
AFK?"). That is already suggest-and-confirm. ForgeLight does **not** build a
parallel risk/suggestion engine — it wraps the skill (decision #6, wrap-not-fork).

## ForgeLight's wrap responsibilities

1. **Inject tagging context** so the skill's judgment is well-informed: repo
   **roles** (so `qa-automation` slices land HITL, §5), **org policy**
   (cautious-domain rules), and the **glossary/ADRs** the skill already consumes.
   No separate content-risk engine — the skill's agent + this context does it.
2. **Extend the issue template** with ForgeLight's structured per-slice
   annotations: `repos-touched`, `contract-changes`
   ([[0001-jira-plan-storage-without-custom-fields]]), `knowledge-refs`
   ([[0008-plan-time-knowledge-curation]]).
3. **Add the HITL *mode*** — a real gap: the skill only does the HITL/AFK
   **binary** and has no concept of `agent-checkpointed` vs `human-owned`
   ([[0018-hitl-human-owned-mode]]). ForgeLight's template extension adds the mode
   selection for HITL slices, surfaced in the same step-4 review.

## Trust-dial via context injection, not a new mechanism

The skill's hardcoded "prefer AFK" is the baseline. A cautious org's posture is
injected as **policy context** ("prefer HITL for anything touching X") that raises
the HITL bar for that org — the same context-injection path as everything else
feeding the skill. No `defaultSliceMode` engine of ForgeLight's own. As trust
builds, the injected posture relaxes toward AFK, which is the "autonomy rate over
time" curve (§9).

The human reviews the skill's already-tagged issues; ForgeLight's job is to feed
the skill well and capture the richer annotations it emits.
