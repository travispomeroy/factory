# Consumer-driven contracts as the designed-for rigorous contract mechanism

The §8 promise that the context map is "derived" from contract changes has a gap:
an OpenAPI diff says *what* changed on the contracts repo, not *who consumes it*
or in which direction — the consumer relationship lives in the consuming service,
not the contract. v1 closes this coarsely; consumer-driven contracts (CDC) close
it rigorously and are the designed-for path.

## v1 (M3): zero-adoption fallback

- Compatibility checking delegates to `oasdiff` over OpenAPI
  ([[0003-contracts-delegate-compat-checking]]).
- Context-map edges are **candidate edges** derived from each slice's
  `repos-touched` × `contract-changes` co-occurrence (with a planner-supplied
  producer/consumer direction hint on the `contract-changes` annotation), then
  **human-confirmed via the knowledge-diff MR**. The factory proposes; a human
  ratifies. "Derived" means "proposed as a byproduct, ratified in review," not
  autonomous precise derivation.

This works against any customer (and the fixture) because it assumes nothing
beyond an OpenAPI contracts repo.

## Designed-for horizon: CDC (Pact / Spring Cloud Contract)

Where an org practices CDC, it is strictly better and slots into existing seams:

- **Directional by construction** — a pact/SCC contract *is* the edge (`C → P`),
  explicit and directed; no co-occurrence guessing.
- **Transport-agnostic** — message pacts / SCC messaging cover Kafka, SQS, and
  other async transports, generalizing "contract" beyond HTTP/OpenAPI.
- **A better compatibility check** — provider-verification breaks only when a
  change violates an expectation a *real consumer declared* (consumer-specific,
  low false-positive), upgrading the §3.3 check.
- **The Pact Broker is the context map** — it maintains the provider↔consumer
  graph natively, so the map is *projected from the broker*, not derived.
- **A factory capability**: agents author/maintain the CDC tests between producer
  and consumer — the contracts-as-coordination-spine conviction in its strongest
  form.

It requires no new architecture: just another contract format + another
configured compatibility command under ADR-0003's delegate-the-check principle,
plus a second source for map derivation (broker projection alongside the
co-occurrence fallback).

## Why not v1

CDC is a heavyweight org practice (consumers write pacts, providers verify in CI,
a broker is stood up). ForgeLight cannot assume it, so it cannot gate v1 or the
fixture. A latent selling point: where a customer lacks CDC, the factory can
*introduce* it (agents writing the first pacts) — a "leaves the org smarter"
story — but auto-introducing CDC org-wide is a behavioral change to gate
carefully, not a default.
