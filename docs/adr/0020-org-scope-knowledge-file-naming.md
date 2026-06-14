# Org-scope knowledge files get an ORG- prefix (resolves #1)

"Context map" meant two different things at two scopes — a collision that is a bug
by the grill skill's own ubiquitous-language rule:

- The grill skill's `CONTEXT-MAP.md` is **intra-repo**: it appears at a repo root
  when that one repo holds multiple internal bounded contexts.
- ForgeLight's §8 "context map" is **org-level, inter-service**: which services
  own which domains and who talks to whom.

Similarly the §8 "org glossary" collides with per-repo `CONTEXT.md`.

## Decision

Org-scope artifacts in the `knowledge`-role repo get a distinct **`ORG-` prefix**,
so a human or agent knows the file's scope from its name alone:

- Org context map → **`ORG-CONTEXT-MAP.md`**
- Org glossary → **`ORG-CONTEXT.md`**
- Per-repo `CONTEXT.md` / `CONTEXT-MAP.md` keep their bare names (grill-skill
  convention, unchanged, team-owned).
- Pattern registry and org ADRs (`docs/adr/`) do not collide — no prefix.

Filename-as-documentation was chosen over disambiguation-by-location because
humans use these files directly, not just agents, and a distinct name is
self-explanatory where "scope inferred from which repo it's in" is not.

## Notes

- The grill skill's format (`## Contexts` + `## Relationships`) is **fractal** and
  used unchanged at org scope: contexts are services, relationships are
  inter-service edges (the derived-and-confirmed candidate edges from
  [[0014-consumer-driven-contracts-horizon]]).
- This validates #1's leaning (master map in the knowledge repo; per-repo files
  stay team-owned) and resolves the collision the leaning flagged.
- Repo **role** reinforces the naming: ForgeLight treats the knowledge repo's
  `ORG-*` files as org-scope by role, never as that repo's internal contexts.
