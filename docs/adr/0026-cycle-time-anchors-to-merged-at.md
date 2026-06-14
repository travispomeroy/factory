# Cycle-time END anchors to GitLab merged_at, never the lazy Jira transition

v1 is serverless: MR merge state is observed by **polling on demand** (§6) — only
when `forgelight status`/`clean`/`verify` runs. So the Jira terminal transition
fires whenever a command next runs, which can be hours or days after the actual
merge. If cycle time measured to that transition (or to observation time),
arbitrary polling lag would inflate ForgeLight's cycle time and corrupt the
rigorous DORA baseline metric ([[0013-attention-is-absolute-cycle-time-is-the-baseline]]).

## Decision

- On observing a merge, ForgeLight records the MR's GitLab **`merged_at`** into
  the event log.
- It still performs the Jira terminal transition lazily, but that is for **human
  visibility only — explicitly not the measurement source.**
- **Cycle-time END = the event-log `merged_at` of the last feature MR.** Polling
  lag does not change the measured number.
- **Baseline symmetry, disclosed:** pre-ForgeLight stories use GitLab `merged_at`
  of the linked final MR where they map to MRs; fall back to the Jira terminal
  transition only where they do not — and the report **states which endpoint each
  side used** (same candor as the "excludes MR review" label), so the comparison
  is never silently apples-to-oranges.

## Hard invariant

ForgeLight's own lazy Jira-transition timestamp is **never** the measurement
endpoint; the actual merge time always is. The Forge's deployment webhooks (M7)
make transitions timely for humans but do not change the measurement, which is
already anchored to `merged_at`.
