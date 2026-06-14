# ForgeLight Test Harness — Plan

How we validate ForgeLight as we build it. This is a living plan; edit freely.

## What the harness is

ForgeLight does **deep vertical implementation across the repos of a distributed
system**. So the harness is a set of **graduated fixture distributed-systems**
(XS → XL by repo count and dependency-graph depth) that ForgeLight is *pointed at*
to implement real features end-to-end. The north-star UX:

> "Run the latest ForgeLight on the **M** fixture, implement feature **gift-cards**,
> and assert the outcome."

It is **not** a design-conformance / ArchUnit checker (an earlier misread). It is
an outside-in acceptance harness that exercises the actual product.

## Core principle: complexity tracks ForgeLight's buildout

**The harness is only ever as complicated as what ForgeLight can currently do.**
Fixtures are built *just-in-time*, when a milestone needs them — we do not stand
up the XL org while ForgeLight can't plan a single slice. Two axes, and the
harness runs only the **valid intersection**:

1. **System size** (XS→XL) — distributed complexity of the fixture.
2. **ForgeLight capability** (M0→M7) — what the tool can do.

Today only the `M0 / CLI-surface` cell is live (see "Today" below).

## The domain — one platform, five fidelities (nested)

A single fictional **commerce/payments platform**, rendered at increasing
fidelity, so the same feature can be posed at different blast radii and the tiers
nest (XS is one repo lifted out of XL). Reuses design.md's own vocabulary.

### Full platform (= XL), three bounded contexts + org repos

- **Commerce context**
  - `commerce-protos` (role: contracts, OpenAPI)
  - `catalog-service`, `pricing-service`, `inventory-service`, `cart-service`,
    `order-service` (role: service)
  - `storefront-web` (role: client)
- **Payments context**
  - `payments-protos` (contracts)
  - `payment-service`, `wallet-service`, `ledger-service` (services)
  - `billing-admin-web` (client)
- **Identity context**
  - `identity-protos` (contracts)
  - `account-service`, `auth-service`, `credit-service` (services)
- **Org-level**
  - `commerce-e2e` (role: qa-automation)
  - `org-knowledge` (role: knowledge)

### The ladder (each tier is a subset of the next)

| Tier | Repos | Composition (subset of the full platform) | What it exercises in ForgeLight |
|---|---|---|---|
| **XS** | 1 | `catalog-service` standalone (self-contained data, no external contract) | degenerate N=1 workspace (ADR-0002 uniform-at-1); simplest plan→1 slice→MR |
| **S** | 2 | `commerce-protos` + `catalog-service` | **= design.md's M1 north-star**; contract→service tracer bullet; contracts-first ordering |
| **M** | ~10 | full Commerce context (`commerce-protos` + 5 services + `storefront-web`) + `commerce-e2e` + `org-knowledge` | wave scheduling, parallel slices, multi-repo slice workspaces, knowledge hydration, MR chains, receipts |
| **L** | ~20–25 | Commerce + Payments + Identity contexts (3 contract repos + representative services + clients) + `commerce-e2e` + `org-knowledge` | context map, cross-context contract compatibility, value ledger/report at scale, escalations |
| **XL** | ~50+ | full platform fanned out, with **per-team ownership** (team-commerce / team-payments / team-identity) | the Forge (M7): in-flight cross-team collisions, optimistic-collision gates (ADR-0025), multi-tenancy |

## Feature catalog (problem spaces per tier)

Features have a known expected **blast radius** (which repos/layers a correct
implementation must touch). Same feature names reused across tiers where the
domain nests, so blast radius is comparable.

- **XS**
  - `add-discontinued-flag` — add a `discontinued` boolean to the product model and
    expose it on `GET /products/{id}`. One-repo vertical.
  - `add-product-search` (in-service variant) — search endpoint, no contract repo.
- **S**
  - `product-search` — the canonical tracer bullet: new search operation in
    `commerce-protos`, then implementation in `catalog-service`. Contract-first.
  - `add-product-rating` — rating field added to contract + service.
- **M**
  - `promo-codes` — `commerce-protos` + `pricing-service` + `cart-service` +
    `order-service` + `storefront-web` + `commerce-e2e` + an `org-knowledge` ADR.
  - `reserve-stock-on-add-to-cart` — `cart-service` + `inventory-service` +
    `commerce-protos` + `commerce-e2e`. Cross-service within one context.
- **L**
  - `buy-now-pay-later` — spans Payments (`payment-service`, `ledger-service`),
    Identity (`credit-service`), Commerce (`order-service`, `storefront-web`).
    Cross-context contracts.
  - `gift-cards` (full) — `wallet-service` + `payments-protos` + `order-service` +
    `cart-service` + Identity stored value. Cross-context.
- **XL**
  - `shared-protos-collision` — team-commerce adds search while team-payments adds
    a settlement field to a shared contract concurrently → exercises collision
    detection + escalated gate.
  - `add-audit-trailer` — maintenance-style change rippling across many repos.

## Capability matrix — what's live when

| ForgeLight at… | Harness can assert | On fixture |
|---|---|---|
| **M0 s01 (today)** | build runs; `--help` lists the command surface with one-liners; unimplemented commands return a clean message; smoke-tested via Spring Shell API | *none* (no repos driven yet) |
| **M0 (later slices)** | `init` scaffolds `.forgelight/`; `forgelight.yaml` registry loads/validates; worktree manager creates/prunes/crash-recovers workspaces; `status`/`clean`/`resume` | XS/S repos used as **throwaway registries + worktree targets** (no story flow yet) |
| **M1** | one story end-to-end: plan → 1 slice → critic → MRs raised; terminal gates; resumability | **S** (the north-star) |
| **M2** | waves, parallel slices, multi-repo slice workspaces, rebase/merge, review budgets, escalated gates | **M** |
| **M3** | contract compatibility checks, contracts-first scheduling/MR chains, MR dependencies | **S** / **M** |
| **M4** | knowledge hydration + diffs, retro step, receipts with autonomy scoring, `report` | **M** |
| **M5** | QA-role behaviors, pending-test generation, `verify` against an environment, defect filing | **M** |
| **M6** | Slack/Teams channels, Confluence projection, Docker executor, deploy-webhook verify | **M** |
| **M7** | the Forge: hosted orchestrator, cross-team collisions, multi-tenancy | **XL** |

## Fixture mechanics

- **Materialization:** checked-in minimal **template repos** under
  `harness/fixtures/<tier>/`, cloned/copied into **throwaway temp git repos** per
  harness run (same approach the M0 worktree-manager tests use). Deterministic,
  inspectable, hand-editable.
- **Each repo is buildable** with a declared check command (design.md §5), kept
  minimal. Start uniform (Spring Boot services + OpenAPI contracts checked with
  `oasdiff`, per ADR-0014); polyglot realism is a later option — **OPEN: fixture
  stack** (uniform-Java vs. polyglot).
- **Assertions are properties, not golden diffs** (agents are non-deterministic):
  right repos touched, branch topology (`forgelight/story|slice/<KEY>`), MR chain
  order (contracts first), checks green, acceptance criteria met. Each fixture
  feature ships with its expected-blast-radius spec as the oracle.
- The harness drives **the real `forgelight` binary** against the fixtures — it is
  end-to-end, not a mock of the orchestrator.

## Today's concrete scope (M0 slice 01)

Only the CLI surface is real, so the harness today = the CLI-surface check, which
largely exists in `src/test/java/dev/forgelight/cli/CliSmokeTest.java`. Gaps vs.
issue 01's acceptance criteria worth closing:

- assert `--help` shows **one-line descriptions** (criterion 2), not just names;
- assert **bare invocation** lists commands (criterion 2);
- (criterion 1 "single Maven command builds + tests" is a build property, not a test).

No fixture repos are built yet — first need is the **S** fixture for M1.

## Build order (just-in-time)

1. **Now:** harden the CLI-surface check (above). No fixtures.
2. **During M0:** when registry/worktree slices land, add the **XS/S** template
   repos to exercise `init`, config loading, and the worktree manager.
3. **M1:** promote **S** to the full end-to-end north-star (plan→slice→MR asserted).
4. **M2+:** add **M**, then **L**, then **XL**, each when its milestone needs it.

## Open questions

- **Fixture stack** — uniform Java/Spring Boot vs. polyglot for realism.
- **Where the harness lives** — a Maven module in this repo vs. a sibling project;
  and whether fixture template repos live in-repo (`harness/fixtures/`) or in a
  dedicated git location ForgeLight clones from.
- **Assertion oracle format** — how the expected blast radius per feature is
  declared (YAML spec? annotated expectation file?).
- **Feature determinism** — how much variance in agent output the property
  assertions tolerate before a run is "red."
