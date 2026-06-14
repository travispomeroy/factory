# Domain docs layout

Where this repo's domain knowledge lives, and the rules for reading it.

## Layout

- **ADRs** — `docs/adr/`, sequentially numbered (`NNNN-slug.md`). The architecture
  of ForgeLight is captured here (ADR-0001 onward). Read the relevant ADRs before
  touching an area.
- **Glossary** — a per-repo `CONTEXT.md` at the repo root, created lazily when the
  first domain term is resolved. The ubiquitous language is also summarised in
  `CLAUDE.md` ("Ubiquitous language").
- **Operational knowledge** — `AGENTS.md` (how to run/build/test the repo), created
  when there is operational knowledge to record.
- **Org-scope knowledge** (the knowledge-repo role, ADR-0020) uses `ORG-` prefixed
  filenames (`ORG-CONTEXT.md`, `ORG-CONTEXT-MAP.md`) to distinguish from per-repo
  files. Not present in this repo yet.

## Consumer rule

Before modifying code in an area, read that area's `CONTEXT.md` (glossary) and the
relevant `docs/adr/` decisions. Use the glossary's vocabulary in code, comments,
issues, and PRDs. Content in the wrong file is review feedback: `CONTEXT.md` is
definitional, ADRs are decisions, `AGENTS.md` is operational.
