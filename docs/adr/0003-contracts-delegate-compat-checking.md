# Contracts: delegate compatibility checking, don't build a differ

The `contracts` role splits into two separable capabilities with different v1
depth:

- **Contracts-first ordering** (first within a slice, first in the MR chain) is
  format-agnostic — it needs only the repo's role. Shipped fully in M3.
- **Compatibility checking** is format-specific. ForgeLight does **not** build a
  semantic differ. Instead the contracts repo's registry entry declares a
  breaking-change command, and the review phase runs it: a non-zero exit is a
  compatibility failure routed to story review. ForgeLight stays format-agnostic
  by delegating.

**v1 favors OpenAPI**, with `oasdiff` as the configured breaking-change tool.
The M1 two-repo fixture's contracts repo is therefore an OpenAPI spec (cheaper
than a protobuf codegen toolchain — a spec file, not a build step). The §3.2
"proto → service → service → client" illustration should be read as
"contract → service → service → client"; the format is OpenAPI in v1.

A protobuf contracts repo would simply configure `buf breaking` instead — same
delegation, different command.

## Consequences

- The §3.2 tracer-bullet example and any fixture work assume OpenAPI, not
  protobuf. Codegen-before-typecheck operational steps (an `AGENTS.md` concern)
  apply only if a given service generates clients from the spec.
- Compatibility-check quality is bounded by the external tool, not by
  ForgeLight. Good enough for v1; revisit if a customer's contract format has no
  usable breaking-change linter.
