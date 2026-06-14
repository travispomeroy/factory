# Jira plan storage without custom fields

To keep the slice graph fully rehydratable from Jira (§4 invariant) without
requiring Jira admin rights at every customer (decision #7), v1 stores plan data
across three native, admin-free surfaces instead of custom fields:

- **`blocked-by` dependency edges** → native Jira **issue links** (the built-in
  "is blocked by" link type, which works between subtasks). This is the
  dependency graph's real home — not labels.
- **AFK/HITL tag + HITL mode** → **labels** (e.g. `fl-afk`, `fl-hitl`,
  `fl-hitl-checkpointed`, `fl-hitl-owned`). Flat strings are sufficient here.
- **repos-touched + contract-changes** → a fenced, machine-parseable
  `forgelight` block appended to the subtask description, owned and rewritten by
  ForgeLight. Structured but not JQL-queryable in v1.

Custom fields remain an **opt-in upgrade** (#7): when a customer grants admin,
the same data is promoted into queryable custom fields. This makes #7 an
enhancement rather than a contradiction of the rehydration invariant.

## Consequences

- The description-embedded block can be clobbered by a human editing the
  subtask. It needs an unambiguous delimiter, and the parser must tolerate (and
  ideally repair) human edits rather than assuming pristine input.
- Rehydration reads back deterministically from links + labels + the block, so a
  teammate reordering/retagging in Jira is still respected.
