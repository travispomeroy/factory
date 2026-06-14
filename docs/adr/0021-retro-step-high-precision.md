# Retro step: high-precision by construction (resolves #18)

The human MR review is a **correctness** gate on retro proposals, not a **volume**
gate. If the retro proposes many low-value MRs, humans either rubber-stamp (slop
enters the corpus — the org-wiki death §8 warns of) or ignore retro MRs (the
feature dies). So the retro itself must be **high-precision: propose nothing
rather than propose slop.** This is a first-class design constraint, not
"humans will catch it."

## Firing discipline

- **Propose only on a strong, concrete, *located* signal** in the event log —
  e.g. a run that burned multiple iterations rediscovering a specific operational
  fact ("tests failed 3× because the DB container wasn't up" → propose the
  `AGENTS.md` entry "tests require the DB container"). Concrete, repeated,
  traceable to events.
- **Vague signals** (general slowness, one-off blips) → propose nothing.

## Cadence: per-story but conservative (v1)

Per-story is the natural lifecycle fit and the v1 default, with the conservative
firing discipline above. **Cross-story recurrence is the precision upgrade**, not
just an alternative cadence: a cause that bit N stories auto-clears the bar.
Batched cross-story pattern detection is a later enhancement.

## Proposal type drives reviewer routing

- `AGENTS.md` / pattern-registry MRs → the **repo's owning team** (their
  operational/design knowledge).
- Prompt-change MRs → **ForgeLight's prompt owners** (platform/maintainers), and
  **must carry an attached eval run** proving the change fixes the target case
  without regressing previously-green cases.

## Corpus dependency (good circularity)

Prompt self-improvement requires the eval corpus, which is built from the
red/amber stories the autonomy score flags
([[0012-autonomy-score-blunt-boundary-story-level]]). So the retro's most
powerful capability (prompt tuning) unlocks only after enough stories populate
the corpus — correct sequencing. **Until the corpus exists, no prompt proposals;**
v1 retro is `AGENTS.md` + pattern candidates only.
