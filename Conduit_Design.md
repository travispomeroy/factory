# Conduit — Unified Data Movement Platform
### Design Decision Record & Architecture Brief
**Status:** Early-stage, high-level design synthesis · Working draft for design review

---

## How to read this document

- **Body = shaping decisions** — the things that determine how the pieces fit together. Settled *in shape*; figures and thresholds are pending (see Appendix A).
- **`⚠ DEFERRED` callouts = refinements** — decisions that sharpen a piece once we build it. Flagged inline where they arise so we keep tabs, parked until the design has more fidelity.
- **Appendix A = external dependencies & facts to extract** — mostly things to chase down in the org, not design questions.
- **Appendix B = deferred-decisions register** — a consolidated index of every `⚠ DEFERRED` flag for tracking.

---

## 1. Purpose & Founding Principles

Conduit unifies the firm's data-movement tooling — today fragmented across **ETL**, **feeds**, **report-generator**, plus the **SFTP** and **API-Hub** platform services — into a single model that any data-movement engineer can operate, and that lets a client specialist answer *"what did this client receive, and why does it look that way?"* without reading source code.

### The core problem Conduit exists to solve

> The enemy is **not** code, and **not** SQL. The enemy is **opaque, client-specific imperative logic** — behavior discoverable only by reading source. *"Why does Raymond James's file look like that?"* → *"go read the code"* is the precise failure Conduit eliminates. SQL-as-DSL and config-as-DSL are acceptable; **opacity** is not.

### The governing design principle

Every conditional in today's tools splits into two halves:

> **The condition becomes declarative config. The body becomes a named, versioned, tested transform.**

Today's `if (client == RJ) dollarsToCents()` becomes: RJ's config **selects** the `scale_decimal(factor: 100)` transform. The selection is greppable data; the computation is a pure function. They are divorced. This single move recurs in every box.

### The four-box model

|              | **Standard**                                                            | **Custom**                                                          |
|--------------|-------------------------------------------------------------------------|---------------------------------------------------------------------|
| **Ingress**  | Platform-defined acquisition into canonical shape *(today: ETL std)*    | User-directed / bespoke source logic *(today: ETL custom)*          |
| **Egress**   | Opinionated, blessed feed; user selects feed + destination *(feeds)*    | User-composed acquisition: entities + joins + transforms *(report-gen)* |

The axis that separates standard from custom is **who authors the acquisition spec** — the platform (blessed, reusable) or the user (composed, per-feed). Both produce the **same kind of governed, declarative artifact** and run on the **same engine**. That uniformity is what lets any engineer operate any box.

> **Key refinement (see §4):** standard and custom egress are not two separate boxes — they are **one composition surface with a default**. "Standard" = accept the blessed template as-is; "custom" = edit it. The X-axis is a slider, not a wall.

### Non-negotiable constraints (from the sponsor)

- All data movement is described via **config**; no hardcoding of the A→B path.
- "Least moving parts" → corrected to **"fewest moving parts that still deliver the capabilities."** Capabilities (isolation, checkpointing, audit, entitlements) are exempt from simplicity-cutting.
- Required capabilities: checkpoints, replayability, observability, bursty-EoD throughput tolerance, near-real-time (15-minute) freshness.
- One model any data-movement engineer can operate, replacing 3–4 tools that each work differently.

---

## 2. Architecture at a Glance

Conduit is a **movement / orchestration engine**. It does not own delivery, source storage, or domain data. It composes platform services and config-routed connectors around a uniform contract.

### End-to-end egress flow

```mermaid
flowchart TD
    U([User declares feed over logical entities]) --> B{Binding layer<br/>entity → physical source}
    B -->|bulk / co-located| SF[(Snowflake / monolith<br/>bulk primary pull)]
    B -->|fresh / FK hydration| API[(Domain APIs<br/>batched by-ID hydration)]
    SF --> HE[Hydration engine<br/>follow FKs · batch · entitle each hop]
    API --> HE
    HE --> TX[Governed transforms<br/>+ declarative mappings]
    TX --> LZ[/Landing zone — S3 / doc repo<br/>checksum · verify/]
    LZ --> AN([Announce event<br/>+ correlation id])
    AN --> PL[SFTP plane — separate team<br/>deliver · cleanup · confirm]
    PL --> CF([delivery.confirmed event])

    HE -.batch checkpoint.-> CP[(Postgres cursor<br/>+ Redis cache)]
    AN -.lifecycle event.-> ES[(Kafka event spine)]
    CF -.lifecycle event.-> ES
    ES --> PANE[Single pane of glass<br/>+ emitted-vs-confirmed reconciliation]
```

### Component ownership

| Component | Owner | Conduit's relationship |
|---|---|---|
| Domain APIs (logical entities) | Domain teams | Consumes; binds to published OAS shape |
| Snowflake | Snowflake team | Consumes as a bulk-read connector |
| SFTP plane / API Hub | Platform teams (in build) | Consumes; hard event contract |
| Kestra | Platform | Orchestration + task-boundary resume |
| Kafka / Confluent | Platform | Lifecycle event log |
| Movement engine, binding, transforms, checkpoint, event spine | **Conduit team** | **Builds and owns** |

---

## 3. Locked Decisions (settled *in shape*)

### 3.1 Scope & platform boundaries
- **API Hub and the SFTP registry/plane are consumed, not rebuilt.** Conduit does not own SFTP delivery, connection management, transfer retries, or landing-zone cleanup. Egress responsibility ends at **produce → land → announce**.
- **The landing zone (S3 / document repository) is the EoD burst buffer.** It decouples produce-rate from deliver-rate; Conduit generates artifacts as fast as it can while the plane drains at the pace endpoints tolerate. Makes document retention nearly free.

### 3.2 The logical data model (the core abstraction)
- **Users compose feeds from logical entities, never physical sources.** `source: positions`, not `source: Snowflake`. Conduit owns the entity → physical-source **binding**. This one abstraction hides read-path routing, canonical schema, entitlement enforcement, and join-execution strategy beneath a single seam.
- **Domains own and publish their logical entity shape.** The logical shape is the only thing exposed across a domain boundary, and it *is* the canonical entity. Conduit binds to the published shape; the domain lead owns the contract. The schema is not aspirational — it is the domain's public OAS contract.
- **Joins are declarative specifications, executed by the engine — never per-feed code.** The user declares `join positions to accounts on account_id`. Conduit chooses mechanism: push down to Snowflake when entities co-locate; run the governed in-engine executor otherwise. Converting declarative SQL joins into imperative in-memory code joins is **forbidden** — it moves the wrong way on the opacity axis.

### 3.3 Read paths & the hydration engine

```mermaid
flowchart LR
    subgraph Primary["Primary acquisition (where bulk volume lives)"]
        direction TB
        P1[EoD bulk cross-domain] --> P2[(Snowflake / monolith)]
        P3[Fresh / small / few-domain] --> P4[(Domain API / federation)]
    end
    subgraph Hydrate["FK hydration (the dominant pattern)"]
        direction TB
        H1[Slim domains return<br/>entity + foreign keys] --> H2[Dedupe FKs]
        H2 --> H3[Batch fetch-by-ID<br/>off read replicas]
        H3 --> H4[Entitle each hop]
    end
    Primary --> Hydrate
    Hydrate --> OUT[Assembled · transformed · delivered]
```

- **Two read engines behind one uniform connector contract; source is a config-routed value.** Federation/domain-API for fresh, small, few-domain reads (+ free per-domain entitlements). Snowflake for EoD bulk cross-domain joins (co-located, protects operational systems). Their weaknesses do not overlap their strengths — not a default to pick, but **two purpose-fit engines**.
- **The engine is fundamentally a *hydration* engine.** Domains are slim by design: they return their entity plus foreign keys, not hydrated data. Cross-source FK-following is the **dominant** access pattern, not the edge case. Core capability = **batched hydration** (dedupe FKs, bulk-fetch-by-ID), never per-row N+1.
- **A single feed may use both engines:** bulk primary pull from Snowflake/monolith, then batched API hydration to follow FKs. The read-path "war" dissolves — different jobs in the same feed.
- **Entitlement is a system-enforced invariant in the binding layer, enforced transitively across every hydration hop.** The user *selects* the client; the system *enforces* the boundary below the user's reach. An entitled FK does **not** entitle the full related record — every hop re-enforces, or second-hop data leaks. Row-level, on regulated financial data: the highest-stakes invariant in the system.
- **~1-hour freshness boundary separates the engines — but it is a fixable pipeline property, not a Snowflake law.** EoD reports tolerate an hour of staleness by definition. Snowpipe Streaming over existing Kafka events can cut convergence lag if needed.

### 3.4 Transforms & governance
- **Mapping vs computation split.** Declarative mappings (rename, reorder, format, filter-by-selection) are authored freely in config / the column-mapping UI by non-technical users. **All computation is a named, versioned, pure, unit-tested transform, selected by name — never authored inline.** Inline expressions are the YAML-with-`if`-statements trap and are prohibited.
- **Transform contract: pure function** — deterministic, single-purpose, typed in/out, no I/O, no client identity inside. A transform containing a client name or branching on client identity is not a transform, it's a pipeline, and it is rejected (enforced by review + lint). Client-specificity lives *only* in which transforms a config composes.
- **Open contribution, governed admission.** Any team *may author* a transform (solves the bottleneck); it enters the usable library only through a central registry + certification gate + typed contract + versioning (protects the model). Three roles: core team owns engine/registry/gate; domain teams author transforms; specialists compose configs.
- **Versioning is immutable:** a transform version that produced a client artifact is frozen forever (falls out of audit-grade). New behavior = new version.
- **Granularity: parameterized-but-pure.** `scale_decimal(factor: 100)`, not `dollars_to_cents` (sprawl) and not `normalize_currency` (smuggled config).

### 3.5 Execution, isolation & failure
- **Sandboxed isolation, non-negotiable.** A bad pipeline took the current ETL tool down for 20 hours. Two distinct problems: (1) **pipeline-level** — Kestra-supervised, relatively clean; (2) **transform-level** — hot-path, throughput-sensitive at EoD scale, harder. Not one problem.
- **Stateless workers; all run-state externalized.** Any worker resumes any feed — required for bursty scaling.
- **Failure policy is per-feed, recorded in the client feed contract: all-or-nothing OR complete-rows-only.** Under-hydrated rows (present, with null related fields) are **forbidden** in both modes. Complete-rows-only delivery **must** carry explicit completeness metadata — a complete-looking-but-incomplete financial file is worse than no file.
- **Health detection is declared predicates on Kestra, not a bespoke overseer.** Timeout, throughput-floor, error-rate thresholds — declarative, in config. A custom "overseer" that watches/kills/judges becomes the new opaque box. Alert *routing* is legitimately Conduit's, config-driven per feed/client/severity.
- **Kill, timeout, and failure are the same problem — interruption — and checkpointing makes all three recoverable.** Kill is a transition to a checkpointed, replayable state, not a restart-from-zero.

### 3.6 Checkpointing (research-confirmed)

```mermaid
flowchart TD
    subgraph L1["Layer 1 — Kestra-native (free)"]
        S1[source/hydrate] --> S2[transform] --> S3[publish]
        note1[/Task-boundary resume:<br/>RETRY_FAILED_TASK · Replay<br/>kills ETL replay-from-zero/]
    end
    subgraph L2["Layer 2 — Conduit-owned (intra-task)"]
        B1[batch N hydrated] --> CUR[(Postgres:<br/>cursor + publish watermark<br/>durable · audit · idempotency)]
        B1 --> CACHE[(Redis:<br/>hydration cache<br/>hot · disposable · TTL)]
    end
    S1 -.dominant failure lives here.-> L2
```

- **Two layers.** Layer 1 (stage boundaries) is **Kestra-native** — `RETRY_FAILED_TASK` / `Replay` reuse prior task outputs, killing the ETL "replay-from-zero" pain for free. Kestra does **not** checkpoint *inside* a task (confirmed open feature request). The dominant failure (hydration dies mid-source) lives inside a task → intra-stage checkpointing is Conduit's.
- **Checkpoint unit = the hydration batch.** Batch size is the single throughput-vs-recovery knob. Not per-row (overhead), not per-stage (loses too much). No new machinery — it's the boundary the engine already has.
- **Split state by characteristic:** cursor + watermarks → **Postgres** (durable system-of-record, audit, idempotency arbiter); hydration cache → **Redis with TTL** (large, hot, disposable; eviction degrades to re-fetch — never wrong — which is *why* it can live in a volatile store and the cursor cannot).
- **Intra-task resume must be idempotent and externally arbitrated** — the orchestrator can resubmit work that isn't actually dead (network blip). External checkpoint + plane idempotency key prevents double-delivery.
- **Resume preserves consistency only for pinned-as-of (snapshot) feeds.** A resumed live feed spans two timeframes. Declare resumable-consistent feeds as snapshot-sourced.

### 3.7 Delivery handoff contract (with the SFTP plane)
- **Egress = produce → land → announce;** the plane owns delivery, retries-to-land, cleanup, confirmation. **Co-design the contract now** while the plane is still clay.
- **Write-verify-rename-then-announce;** checksum + byte count in the announce message. The plane verifies before sending — prevents delivering a truncated upload.
- **Idempotency key on the handoff; the plane MUST dedupe on it.** Kafka/SQS redelivery is at-least-once; without plane-side idempotency, duplicate delivery of financial files is a bug by construction.
- **Correlation id threaded end-to-end and echoed in the plane's completion event.** This is the dependency that makes the single pane of glass possible.

### 3.8 Observability & audit (the single pane of glass)
- **Separate event/audit spine; the checkpoint store is a projection, not the audit source of truth.** Audit is append-only, immutable, multi-year; checkpoint state is mutable, current, reaped. Opposite lifecycles — merging them breaks the immutability audit requires. The event log is primary; both the audit pane and the checkpoint position are views derived from it.
- **Events → Kafka (append-only log) → projected into a queryable store** for the pane of glass (Postgres to start; Snowflake if volume/retention grows). Kafka can't answer "everything for RJ in March."
- **Transactional outbox is mandatory at audit grade** — emit the event in the same DB transaction as the state change; a relay publishes to Kafka. Otherwise the audit record is sometimes wrong — worse than absent, because it's trusted.
- **Emitted-vs-confirmed reconciliation is a first-class standing query** over the projection (`announce` minus `delivery.confirmed` past a deadline = stuck deliveries).

### 3.9 Delivery doctrine: greenfield design, strangulation delivery
- **Architecture is greenfield** (designed from requirements as if no tools existed); **rollout is strangulation** (wrap today's tools as connectors, replace box-by-box). v1 (a control-plane veneer over untouched tools) was correctly rejected as "designing around people." Big-bang greenfield *build* would ship nothing for ~18 months and die in a budget review. The greenfield design is the **destination**; the legacy-aware design is the **route** — not rivals.
- **Greenfield-for-requirements, not greenfield-in-ignorance.** Mine the old tools for *what* clients need; discard *how* they built it.
- **Incumbent tools become connectors; their teams can own those connectors.** ETL Reimagined → standard-ingress connector; live monolith → Phase-0 bulk-read source; feeds' durable IP (delivery semantics + client config) survives on any read path. Sunk cost and org-ownership are out of the technical tradeoff but managed as a real transition.

---

## 4. The Egress Surface (standard ↔ custom as one continuum)

Standard and custom egress are **one composition surface with a graduated default**, not two boxes. This is the corrected, stronger model: one engine, one UI, one mental model, graduated exposure.

```mermaid
stateDiagram-v2
    [*] --> PickTemplate: select blessed feed
    PickTemplate --> PickDestination: accept opinion as-is
    PickDestination --> Ship: STANDARD path
    PickTemplate --> Forked: uncheck "use as-is"
    Forked --> Compose: edit entities / joins / transforms
    Compose --> Ship: CUSTOM path
    note right of Forked
        Fork = distinct identity
        + audit lineage
        + re-enters validation
        + role-gated edits
    end note
    Ship --> [*]
```

- A feed **begins as a blessed, certified, opinionated template** — the "standard" experience: pick feed, pick destination, ship. The template *knows* which entities it needs (positions + accounts + orders) and how to join them.
- **Modifying it is frictionless but never silent.** Editing forks the feed into a distinctly-identified, **uncertified derivative** that (a) is recorded in audit lineage as *"derived from `positions-standard` v4"*, (b) re-enters validation before shipping to a client, and (c) is gated by what edits the user's role permits.
- The user *feels* a smooth slider from standard to custom; the *system* records a hard fork with governance attached. **Drift is frictionless for the user and loud in the record.**

> **⚠ DEFERRED [D1] — edit tiering.** Do safe declarative edits (mappings, destination) stay self-service while consequential structural edits (new entities, changed joins, entitlement-affecting changes) escalate or require certification? Likely yes, but the exact tier boundary is a build-time refinement.

> **⚠ DEFERRED [D2] — template library growth.** Can a private fork be *promoted back* into a new blessed template (blessed → fork → re-bless lifecycle), or are forks always private one-offs? Determines whether the library grows by promotion or only by deliberate authoring.

### 4.1 Templates are governed exactly like plugins

Same machinery as transform admission — build the governance pattern once, apply to both. Three tiers:

| Tier | Visibility | Certified? | Governs |
|---|---|---|---|
| **Private** | Owner + explicit grantees | No | Owner-RBAC; the author's workshop |
| **Shared** | Team / group grant | No | Owner-RBAC; pre-firm-wide standards |
| **Blessed / org-wide** | Discoverable by all | Yes — via central review board | The "standard egress" defaults |

The fork-and-promote lifecycle and the RBAC tiers are the same structure.

### 4.2 Sprawl prevention via similarity suggestion

Because configs are **comparable** (a payoff of the declarative thesis — you can't diff two blobs of imperative code), Conduit can detect when a feed being built mirrors an existing template and suggest reuse. This is the **structural cure** for the duplicate-job sprawl that ETL has today.

- **Scoped to the user's discoverable set** — otherwise the suggestion enumerates feeds/clients across entitlement boundaries (a side-channel leak).
- **Presented as a diff** — shows exactly what's same/different.
- **Suggest, never force** — a near-duplicate may be *intentionally* different (a contractual carve-out); auto-converging would collapse distinctions that exist for real reasons.

---

## 4.5 The Ingress Surface (standard ↔ custom, mirrored — with three real inversions)

Ingress reuses almost all of egress's machinery (config-routed source connectors, plugin model, mapping-vs-computation split, checkpointing, event spine, sealed identity, data-blind operation, blessed templates, similarity suggestion). It is **not egress run backwards**, however. Three things invert, and they are where the design effort goes.

### 4.5.1 Source connectors (same pattern as read connectors)
Config-routed behind a uniform contract: `source: file | api | snowflake-share | <plugin>`. File-based (SFTP / landing zone) is the bulk of integrations today; API source and Snowflake-share are desired additions; the **plugin model covers the unknown** (open-contribution / governed-admission, same as transforms and templates — you cannot predict every external source).

### 4.5.2 Standard vs custom ingress (one continuum, same as egress)
The X-axis is **how much transformation the inbound data needs to reach logical-entity shape:**

- **Custom ingress** = external schema → logical schema. Real mapping + named transforms (their date format → ours, their enum → ours), *then* split / validate / route. Untrusted-shape, transform-then-fan-out.
- **Standard ingress** = data arrives *already in logical schema*. Mapping is near-identity. **The split still applies** — "standard" means *no schema transformation*, not *no processing*. A standard-ingress file can still be one file that must be scattered to multiple domains. Trusted-shape, possibly-fan-out.

Same blessed-template / fork-to-customize model: a client's file format is a **blessed inbound template** (this shape, these splits, these mappings, these target domains). New client, same format → pick the template. Client changes format → fork + re-validate. Similarity suggestion is *more* valuable here than on egress, because clients send wildly varying formats and "this looks like client B's format, reuse it?" is the structural cure for per-client ingestion sprawl.

### Inversion 1 — the trust boundary flips: validation becomes the central concern

Egress *ends* at the trust boundary (you produced the artifact; you trust its shape). Ingress *begins* at it — **everything arriving is untrusted, unvalidated, possibly malformed, possibly a duplicate, possibly last week's file resent.** Before a byte maps to a logical entity, ingress must validate: is this the expected shape? Is it complete and not a duplicate (idempotency on the *receiving* side)? When it's wrong — reject whole / quarantine / accept-good-rows-and-dead-letter? This is the egress partial-failure decision reappearing as a **per-source validation-and-quarantine policy**, and it is the concern egress let us mostly ignore.

> **Higher-stakes drift twin:** clients change their file format *without telling you*, and there is **no OAS for a client's CSV**. Custom ingress needs **inbound-contract validation that fails loud on drift** — if a client adds or reorders a column, Conduit detects the mismatch and quarantines/alerts rather than **silently mis-mapping**, which would send the wrong columns to the wrong domain — a *data-corruption* event, not merely a failed load. This is higher-stakes than egress drift because the source is uncontrolled and the failure is silent corruption *into* the domains.

### Inversion 2 — the split is fan-out (the inverse of egress's join), unified as the *projection* abstraction

Egress *gathers* many entities into one artifact; ingress *scatters* one file into many entities/domains. "Cols 1–5 are an order → orders domain; cols 6–12 are an account → accounts domain" is **fan-out**, and it reshapes the pipeline spine.

```mermaid
flowchart TD
    F[/Inbound file — client A/] --> V{Validate inbound contract}
    V -->|fails| Q[(Quarantine / dead-letter<br/>per-source policy)]
    V -->|passes| ATOM[Atomically record:<br/>file accepted + N projections owed<br/>+ correlation id]
    ATOM --> OUT[(Outbox: N pending projection-writes)]
    OUT --> O[order projection<br/>cols 1-5]
    OUT --> A[account projection<br/>cols 6-12]
    O --> OM[map → logical Order entity]
    A --> AM[map → logical Account entity]
    OM --> OW{idempotent write<br/>orders domain}
    AM --> AW{idempotent write<br/>accounts domain}
    OW -.confirmed.-> LEDGER[(Ingest ledger:<br/>per-projection status)]
    AW -.confirmed.-> LEDGER
    LEDGER --> RECON{Reconciler:<br/>all N confirmed<br/>by deadline?}
    RECON -->|no| ALERT[surface incomplete ingest]
    RECON -->|yes| DONE([file fully ingested])
```

The **split spec is declarative, never code** (the instant it becomes imperative, opacity returns). It defines a set of **projections**, each with: (a) a selection rule — positional / named-column / row-predicate; (b) a target logical entity; (c) the mapping + named transforms to reach that entity's shape; (d) the target domain; (e) optionally a dependency on another projection (the ordering DAG — see §4.5.3).

The **projection is the unifying abstraction** — simultaneously the unit of splitting, mapping, checkpointing, idempotent write, and reconciliation. One concept, five jobs (the sign it is the right abstraction, and the ingress analog of the egress join spec — richer, because it also carries routing and dependency-ordering).

> **⚠ DEFERRED [D7] — split selection grammar.** Positional, named-column, and row-predicate splits are all needed; conditional splits use *named bounded predicates* (transform-governed, never inline). One-to-many / nested-explosion splits (one row → multiple entity instances) need confirmation as a requirement. The grammar is a build-time refinement; the *projection* abstraction holds regardless.

### Inversion 3 — cross-domain write consistency (KEYSTONE — explicitly NOT deferred)

> **This is not an ingress feature. It is a correctness property of the decomposition itself, and ingress is merely the first workload that cannot avoid it.** The monolith gave ACID across orders and accounts for free; decomposition removed that guarantee by design. *Any* operation writing across domain boundaries now has no transaction to rely on. Whatever is decided here is the pattern **every cross-domain writer in the firm** will need. Deferring it does not make it an ingress problem for later — it leaves a **latent correctness hole in the entire microservices estate**, with ingress as the canary. A failure mid-fan-out (order written, account failed) without this design puts production in an unknown, half-ingested state — worse than rejection, because domains are now silently inconsistent.

**The correct answer is not distributed transactions.** Two-phase commit across domain APIs couples their availability (accounts down ⇒ can't commit to orders either) — the opposite of what decomposition bought. The microservices-correct pattern is **eventual consistency that is guaranteed-no-loss and loud-on-failure**, built from machinery already in this design:

1. **Decompose-and-record atomically (the one *local* transaction needed).** On validation pass, Conduit writes — in a single local transaction in its own Postgres — "file accepted, N projection-writes owed." This is the **transactional outbox** (same pattern as the event spine). After commit, the file *cannot be lost*; every owed write is durable. The atomic unit is *"I have accepted responsibility for N writes,"* not *"I have performed N writes."*
2. **Each projection writes independently and idempotently** (file id + projection id as the key; the domain dedupes). No 2PC, no coupling. Same idempotency contract as the egress delivery handoff, on the inbound side.
3. **Retry-to-convergence.** A failed account-write is an owed outbox entry that retries with backoff until it succeeds or escalates. The half-written state is **real but temporary and self-healing** — the outbox knows exactly what is still owed.
4. **Ingest ledger + reconciler makes inconsistency visible.** Per-projection status keyed by correlation id; a reconciler checks "all N confirmed by deadline?" and **surfaces an incomplete ingest** if not. This is the exact mirror of egress's emitted-vs-confirmed reconciliation, pointed at ingest. "God only knows" becomes "the reconciler knows, and it's paging someone."

**The part that is firm-wide, not Conduit's alone — the receiving domains must tolerate the temporary inconsistency.** If orders has the order but accounts lacks the account, and a reader joins across them, what happens? This is the keystone sub-decision and the cleanest proof it cannot be deferred:

- **Domains tolerate temporary dangling cross-boundary references** (healthy default; decomposed domains *should not* assume cross-boundary referential integrity anyway).
- **Ordering matters** (account must exist before order) ⇒ projections become an **ordered DAG**; the outbox waits for prerequisites. Still not a distributed transaction — *ordered* eventual consistency.
- **Compensation/retraction genuinely required** (a permanent dangling order is harmful) ⇒ **saga**. The heavy, rare exception — reserved for where domains *cannot* tolerate dangling refs and the write is unrecoverable.

> **🔑 KEYSTONE [K1] — cross-domain ingest consistency (NOT deferred; recommended default + firm-wide ratification needed).** Conduit's default: outbox + idempotent independent writes + retry-to-convergence + reconciler-visibility (eventual consistency, no-loss, loud-on-failure). Two decisions the **firm** (not just Conduit) must ratify, surfaced by Conduit as the first cross-domain writer: **(a)** do receiving domains tolerate temporary cross-boundary dangling references? (if not → ordered-DAG projections); **(b)** is compensation/retraction ever required? (the rare saga case). *Context: the ETL lead is currently deferring the distributed-transaction decision for existing tools. This document refuses that deferral on the record — it is a foundational property of the decomposition, and discovering it in an incident is the failure mode to avoid.*

---

## 5. Entitlements (three orthogonal planes)

ETL today has **no entitlements** — every job visible to everyone, full read-write to all. Conduit's entitlement model is therefore a **headline feature and a change-management problem**: users are habituated to total-open-access, so restriction will feel like capability loss. The framing that defuses it: **RBAC is what makes safe self-service possible.** No entitlements, no safe composition — they're a pair.

The critical correction: **building a feed and seeing its data are different rights, and most authors have the former without the latter.** A junior analyst authors, tests, runs, and operates the RJ positions pipeline and **never sees a single RJ position**. A senior, trusted client-implementation specialist can build *and* see. **Build-without-see is the default.**

```mermaid
flowchart LR
    subgraph Planes["Three orthogonal entitlement planes"]
        FR[1 · Feed RBAC<br/>build / own / edit / run<br/>the RECIPE]
        OV[2 · Operational visibility<br/>see a feed RAN + metadata<br/>data-BLIND]
        DV[3 · Data visibility<br/>see the CONTENTS<br/>strictly gated]
    end
    Analyst([Junior analyst]) --> FR
    Analyst --> OV
    Specialist([Senior specialist]) --> FR
    Specialist --> OV
    Specialist --> DV
```

### 5.1 Conduit must be fully operable data-blind

This is a pervasive design constraint, not a feature. Every data-touching surface needs a blind mode, because the normal operator is not data-entitled:

- **Preview / test** — schema-only, masked (`balance: ████`), or synthetic data. Validate *shape and mapping* without seeing *values*. (Danger: a naive "preview" button that shows the junior analyst live RJ balances.)
- **Debugging** — report *what* failed (hydration timeout, transform threw on null) without showing the *failing data*. (Danger: error paths reflexively dump the payload — a compliance violation here.)
- **Audit pane is two-layered** — lifecycle/metadata (a feed ran, 47k rows, delivered, confirmed) is operator-visible; payload/content is data-entitled. The analyst sees "it delivered"; the specialist sees "what was in it."

### 5.2 Two runtime enforcement points, two identities

- **Machine path (feed running):** the data flows **sealed** from source → artifact → client destination, surfacing to no human. Entitlement is *"source data → permitted destination"* (RJ positions → RJ endpoint), enforced in the binding/delivery layer. No human entitlement needed because no human sees it.
- **Human-inspection path (preview/debug/audit-content):** entitlement is *"is this person allowed to see this client's data,"* enforced at the viewing surface, against the individual.

This dissolves the "N entitlement checks woven through hydration" worry: the hydration loop enforces *the feed's* data-access (machine); *human* data-entitlement is a separate gate only on inspection surfaces.

### 5.3 Runtime identity vs authorization (the "feed cannot die" resolution)

A feed must outlive any individual — so its **runtime identity cannot be a person** (delegated-authority is rejected for this reason). But sensitive-data movement needs **human accountability** for going to production. These are separable:

- **Runtime identity = durable sealed service identity.** The feed executes under a system principal, governed by permitted-destination. No person is load-bearing at runtime → **no departure can kill the feed.**
- **Production authorization = a human accountability event, recorded immutably in the feed's versioned lineage.** An *entitled* human signs off: *"Specialist J. Doe, data-entitled for RJ, validated `positions-RJ` v4 for production on 2026-03-01."*
- **The sign-off is a historical fact, not a living grant.** It's true forever, even after the signer leaves — like a signed contract. The feed never runs *as* or *because of* that person. Accountability is preserved *and* the feed is immortal.

```mermaid
stateDiagram-v2
    [*] --> Draft
    Draft --> Validated: entitled human sign-off<br/>(bound to version hash)
    Validated --> Production: runs under sealed identity
    Production --> Production: each run re-checks LIVE entitlement<br/>(fail closed if revoked)
    Production --> Draft: any modification<br/>(sign-off no longer applies)
    note right of Validated
        Sign-off attests to design/intent.
        It NEVER confers data-access.
    end note
```

- **Sign-off binds to the feed version (content hash).** Any modification re-enters unvalidated and needs fresh sign-off — same rule as fork-breaks-certification. Stops silent drift from riding a stale blessing into production.
- **Two layers of "may this run":** human validates *intent* (once, immortal record); system validates *entitlement* (every run, live, **fail-closed**). Because the sign-off never confers data-access, it cannot outlive a revoked entitlement — the runtime check is the live authority.

> **⚠ DEFERRED [D3] — sign-off inheritance.** Does a feed instantiated from an already-blessed template inherit the template's certification (so the standard path needs *no* per-feed sign-off, and only *drifting* from the template triggers it), or is sign-off always per-feed? Elegant if inherited: the same checkbox that forks the template also triggers re-validation.

> **⚠ DEFERRED [D4] — sign-off expiry.** Sign-once (runs until the version changes) vs periodic re-validation (good for N months, then re-attest). Some regulated environments require the latter. Leaning sign-once for correctness + live entitlement re-check for currency.

> **⚠ DEFERRED [D5] — sealed-identity scope.** One service identity for all feeds, or per-domain / per-sensitivity-tier identities? Affects blast radius if an identity is compromised.

---

## 6. Technology Decisions

Decided by **problem-shape matching, not tool availability.** "We have it and it's powerful" is never a reason; the shape of the workload is the only reason.

| Technology | Role | Rationale / boundary |
|---|---|---|
| **Kestra** | Orchestration; task-boundary resume; declared health predicates | In stack; fits. Free Layer-1 checkpointing. Does **not** do intra-task checkpointing. |
| **Kafka / Confluent** | Lifecycle event log; plane handoff messaging | Shape-matched: append-only, ordered, multi-consumer. **Not** the multi-year system-of-record (that's the projection store). |
| **Snowflake** | Bulk co-located cross-domain joins; candidate audit projection store | Best for bulk; protects operational systems. Entitlement migration is the gating dependency. Not a movement engine. |
| **Domain APIs / federation** | Fresh/small reads; batched FK hydration | GraphQL federation is defensible **for hydration** (its home use case) *if* resolvers batch (dataloader) and initial sets are bounded. Bulk fan-out melts operational APIs → route bulk to Snowflake. |
| **Postgres** | Checkpoint cursor/watermarks; audit projection (initial) | Durable system-of-record; transactional outbox. |
| **Redis** | Hydration cache (hot, disposable, TTL) | Eviction degrades to re-fetch — never a correctness failure. |
| **S3 / Document Repository** | Landing zone / burst buffer; artifact retention | Decouples produce-rate from deliver-rate. |
| **Apache Flink / Spark** | **DEFERRED** — held for a future streaming quadrant only | Stream engine; wrong shape for bounded batch hydration. Its checkpointing is stream-operator state, not feed cursor/cache — false savings. Adopting it as the engine breaks "any engineer operates any box." Right tool, wrong problem. |
| **Decodable** (Flink + Debezium, managed) | **NOT the movement engine.** Candidate for the *streaming quadrant* and specifically for **Debezium-CDC Snowflake convergence** | It *is* managed Flink + Debezium → same wrong-shape verdict as Flink for batch hydration; owning a Confluent license lowers cost, not shape-fit. Two risk flags: **acquired by Redis** (roadmap/longevity) and **cloud-first deployment** — BYOC mode must be verified to keep regulated data fully on-prem before it could be used at all. *Genuine near-term angle:* Debezium CDC → Kafka → Snowflake could shrink the ~1-hour convergence lag (a layer *beneath* Conduit, not Conduit itself). |

> The **15-minute freshness** requirement is a scheduled **micro-batch** (Kestra cron), not streaming — no Kafka in the path, no Flink. True streaming, if it ever materializes, is a separate quadrant; the connector contract already has a clean slot for it.

---

## 7. Build & Migration Sequencing

### Read-path phasing
1. **Phase 0** — EoD bulk reads the still-live monolith (`source: legacy-monolith`) behind the connector contract. Entitlements + free joins already work; zero dependence on unbuilt vapor. Doubles as the **validation harness for the connector contract** (if monolith→Snowflake later is one config line, the contract held).
2. **Phase 1** — fresh/small reads move to federation/domain APIs as domains peel off the monolith.
3. **Phase 2** — flip EoD bulk to Snowflake when row-level entitlements land (one config change per flow if the contract held).

### Box phasing (strangulation)
1. **Egress-custom first** — highest thesis-leverage, least-defended incumbent (report-gen), validated prototype available. First migrated pipeline must be **low-stakes, low-periodicity (no quarter-end demon), cooperative owner** — a dress rehearsal for the machinery, not a trophy.
2. **Egress-standard second** — inherits the engine; canned base classes become governed declarative specs; forces the bulk read-path commitment.
3. **Ingress last** — most politically loaded; let ETL Reimagined bake and absorb it once the native model is proven.

### Migration governance (convert abstract acceptance into a signed contract while goodwill is high)
- **Freeze incumbent tools to new work** once Conduit serves a box — new pipelines/enhancements go to Conduit or wait; legacy is break-fix only. *Confirm the room agreed to FREEZE, not merely MIGRATE.* Without the freeze, you migrate a growing target forever.
- **Semantic-parity A/B harness** — a costed deliverable, not a checkbox. Compare on *meaning* (wrong amount, missing row, mis-mapped field), not *bytes* (ordering/formatting differ harmlessly).
- **Bug-compatibility decision process** — when Conduit is right and legacy was wrong, decide fix-the-client vs deliberately replicate-the-bug, routing any replication through a **named, versioned transform** so the quirk becomes explicit, not re-hidden.
- **Per-pipeline parity spec + parallel run spanning ≥ one full business cycle** (catches quarter-end / corporate-action behavior) + a named **sign-off authority** accountable for "safe to cut over." This is where the ETL team's periodicity knowledge is irreplaceable.
- **Stagger parallel runs** to cap the EoD double-load during overlap.

### Two foundational guards
- **Build the event spine first, beneath authoring.** Pipelines that run but can't be observed are the painful retrofit; the invisible feature is the foundation.
- **Put a clock on the two-design comparison.** It exists to ratify destination-plus-route and pick the first box — not to perfect diagrams. A third whiteboard round signals you've crossed from designing into avoiding.

---

## 8. Top Risks

| Risk | Shape | Mitigation |
|---|---|---|
| **Operational-API saturation at EoD** | Bulk fan-out (incl. via GraphQL) pounds operational stores at close — the coupling decomposition exists to kill, re-entering the back door | Route bulk to Snowflake/monolith; replica-backed bulk endpoints (gate + detect + contain); load model before committing |
| **Entitlement leak across hydration hops** | An entitled FK hydrates a related record the client/operator isn't entitled to | Re-enforce at every hop in the binding layer; system-enforced invariant, not a user predicate; data-blind operation |
| **Opacity re-entry** via 5% escape hatch / opaque canned specs / ungoverned plugins | Hard cases leak into inline logic — Conduit becomes tool #5 | Governed entity-extension only; canned specs are declarative artifacts; pure-function transform contract + registry + certification |
| **Uneven platform adoption** | Conduit's correctness depends on contracts owned by teams shipping at different speeds | Make encouraged properties enforced + visible; co-design contracts now; Conduit detects/reroutes/alerts on non-compliance |
| **Duplicate financial-file delivery on replay** | At-least-once messaging + resume re-publishing | Stable artifact identity + plane-side idempotency key + publish-watermark in checkpoint |
| **Strangulation never finishes** | "Temporary" legacy connectors ossify; Conduit becomes a veneer (v1 resurrected) | Greenfield design defines "done"; freeze incumbents to new work; measure migration progress |
| **Incomplete file consumed as complete** | Partial delivery looks whole; client reconciles against a hole | Forbid under-hydrated rows; mandatory completeness metadata; partial is a recorded client-contract decision |
| **Data exposure to non-entitled operators** | Preview/debug/audit surfaces leak regulated data to the analyst who built the feed | Full data-blind operation; masked/synthetic preview; data-blind error reporting; two-layered audit pane |
| **Half-ingested cross-domain state** | Fan-out write partially succeeds; domains silently inconsistent ("god only knows") | Outbox (no-loss) + idempotent per-projection writes + retry-to-convergence + reconciler-visibility; firm-wide ratification of domain dangling-ref tolerance (K1) |
| **Silent inbound mis-mapping** | Client changes file format (no OAS); columns mis-routed to wrong domain = data corruption into domains | Inbound-contract validation that fails loud on drift; quarantine, never silent-map |
| **Poison-message / quarantine backlog** | A malformed or repeatedly-failing inbound file blocks or floods the pipeline | Per-source quarantine + dead-letter with bounded retry; backlog is observable and does not block healthy feeds (see QA-7) |

---

## 9. Future-State Team Topologies

The team structure is not an afterthought — it is the *payoff* of the architecture. The whole point of one model that any data-movement engineer can operate is to **scale teams by adding flow-builders without growing the core**, replacing today's 3–4 tools-each-with-its-own-team with one platform and many flow teams.

### 9.1 The shape: a platform team + many stream-aligned flow teams

```mermaid
flowchart TD
    subgraph Core["Core Conduit Platform Team (platform team)"]
        direction TB
        ENG[Engine · binding layer · connector contract]
        GOV[Registries + certification gates<br/>transforms · templates · plugins]
        OBS[Event spine · checkpoint · audit pane]
        REV[Central review board<br/>certifies transforms / templates / plugins]
    end

    subgraph Flow["Data-Movement Flow Teams (stream-aligned)"]
        direction LR
        FT1[Flow Team A<br/>client impl specialists<br/>+ engineers + product]
        FT2[Flow Team B]
        FT3[Flow Team C ...]
    end

    Core -->|provides a paved road:<br/>self-service platform + governed libraries| Flow
    Flow -->|author flows · author transforms/templates<br/>submit for certification| Core
    Flow -.->|consume| DOMAINS[(Domains · Snowflake · planes)]
```

- **One Core Conduit Platform Team** owns the engine, the binding layer, the uniform connector contract, the event spine, checkpointing, the audit pane, the registries, and the certification gates. It owns the *platform*, **not the flows**. Its product is the paved road; its customers are the flow teams. (Team Topologies vocabulary: a **platform team** offering a self-service platform.)
- **Many Data-Movement (Flow) Teams** — "data pipe" teams — own and understand specific data flowing in and out. Each is a small mix of **client-implementation specialists, engineers, and product people**, and they **build their flows using Conduit** without needing the core team in the loop for everyday work. (Team Topologies: **stream-aligned teams**.)

### 9.2 Why this beats splitting by inbound/outbound

The tempting alternative — an inbound team and an outbound team — is the **wrong cut**, and the architecture explains why:

- The whole design effort went into making ingress and egress **the same model** (the projection abstraction, one engine, one governance, one set of contracts). Splitting teams by direction would re-fragment along the exact seam we worked to erase, and re-introduce "the inbound people work differently from the outbound people" — a micro-version of the 3–4-tools problem.
- Flows are better organized by **domain / client / data-area** (the team that owns "everything about how RJ's data moves, in and out") than by direction, because the *knowledge* that makes a flow correct is domain/client knowledge, not inbound-vs-outbound mechanics. A flow team fluent in Conduit operates any box.
- So: **cut teams along streams of data ownership, not along the inbound/outbound axis.** A flow team may do both directions for its area. The four-box model is a property each flow team operates *within*, not an org boundary.

### 9.3 The three roles, mapped to the governance model

The governance tiers (open contribution, governed admission) define three roles that can sit *within* a flow team or span teams:

| Role | Who | Does | Governed by |
|---|---|---|---|
| **Platform engineer** | Core team | Engine, contracts, registries, gates | — (owns the rails) |
| **Flow author** | Flow teams (specialists, engineers, product) | Compose feeds from logical entities + blessed templates + named transforms; pick destinations | Feed RBAC; certification on drift |
| **Transform / template author** | Flow-team engineers (open contribution) | Author new transforms, templates, source/destination plugins | Central review board (admission) |

The progression is the team-scaling story made concrete: most flow authors live at the **compose-from-blessed-library** level (high-throughput, low-risk, any-engineer); when a flow needs something new, a flow-team engineer **authors a transform/template/plugin** and submits it to the **central review board**; once blessed, it's a dropdown for every other flow team. **Authorship is distributed across flow teams; admission is centralized in the core team's review board.** The core team does not become a bottleneck for building flows — only for *admitting new shared capability*, which is the correct and much smaller bottleneck.

### 9.4 The pitfall to design against: the core team becoming a flow bottleneck

The failure mode for this topology is the platform team getting pulled into building or debugging individual flows — at which point it stops being a platform team and becomes a shared-services bottleneck, and the "scale by adding flow teams" promise dies. Guardrails:

- The platform must be **genuinely self-service** — if flow teams *can't* build without core-team help, the topology is fiction. (This is why the data-blind operability, the similarity-suggestion, the blessed-template library, and clear error reporting are not just features — they are what make the flow teams *independent*.)
- The core team's load must scale with **platform surface**, not with **number of flows**. Review-board throughput scales with *new capability*, not with *new feeds*.
- **Conway watch:** the platform/flow split is the org expression of the engine/config split. If the core team starts owning configs, or flow teams start forking the engine, the topology has drifted and the architecture will drift with it.

> **⚠ DEFERRED [D8] — flow-team boundaries.** The exact cut of flow teams (by domain? by client segment? by business line?) and whether the central review board is one body or federated-per-area is an org-design decision for higher fidelity. The *shape* (one platform team + many stream-aligned flow teams; distributed authorship, central admission) is the recommendation. **Owner: 🟨 PRODUCT / leadership.**

---

## 10. Capacity & Elasticity Under Burst

The question an infra/devops lead asks first: **what does this look like at full EoD burst, which parts scale with demand, and what will it take to run?** This section answers the *shape* (what's elastic, what's fixed, where the real ceiling is) and gives a **capacity model** rather than a fabricated service count — because the count is a function of facts not yet measured (see §10.3).

### 10.1 What's elastic, what buffers, what's the ceiling

```mermaid
flowchart TD
    subgraph TRIG["Trigger — fixed"]
        K[Kestra<br/>fires N feeds at EoD]
    end
    subgraph ELASTIC["🟢 ELASTIC — scales horizontally with demand"]
        W1[Stateless worker]
        W2[Stateless worker]
        W3[Stateless worker]
        WN[... worker N<br/>add/remove on demand]
    end
    subgraph CEILING["🔴 THE REAL CEILING — not yours, rate-limited"]
        DR[(Domain APIs /<br/>read replicas)]
        PL[SFTP plane /<br/>client endpoints]
    end
    subgraph BUFFER["🟡 BURST BUFFER — absorbs spikes by design"]
        LZ[/Landing zone — S3 / doc repo<br/>effectively unbounded capacity/]
    end
    subgraph FIXED["⚪ FIXED / SHARED — scales slowly, not per-burst"]
        PG[(Postgres<br/>cursor + audit projection)]
        RD[(Redis<br/>hydration cache)]
        KF[(Kafka<br/>event spine)]
    end

    K --> ELASTIC
    ELASTIC -->|read / hydrate<br/>BACKPRESSURE here| CEILING
    ELASTIC -->|produce artifacts fast| BUFFER
    BUFFER -->|drain at endpoint-tolerated pace| PL
    ELASTIC -.checkpoint each batch.-> PG
    ELASTIC -.cache fetched entities.-> RD
    ELASTIC -.lifecycle events.-> KF

    style ELASTIC fill:#e8f5e9
    style CEILING fill:#ffebee
    style BUFFER fill:#fff8e1
    style FIXED fill:#f5f5f5
```

**The single most important thing on this diagram for an infra lead:** adding Conduit workers (🟢) does **not** increase throughput past the domain-API / read-replica ceiling (🔴). The system's burst capacity is gated by what is *downstream and not owned by Conduit* — the domains' read replicas and the clients' endpoints — not by how many workers run. **"Scale Conduit" is the wrong lever past that ceiling.** The right levers are: (1) the **burst buffer** absorbs the produce-side spike so workers never block on slow delivery; (2) **backpressure / rate-limiting** at the worker→domain edge stops Conduit from melting a domain at the ceiling; (3) the domains **provisioning read replicas** is what actually raises the ceiling — and that's their capacity decision, not Conduit's.

### 10.2 The four tiers, and how each behaves at burst

| Tier | Components | Behavior at full burst | Scaling lever |
|---|---|---|---|
| 🟢 **Elastic** | Stateless workers (hydration + transform execution) | Scale out to consume the queue; any worker resumes any feed (state is external) | Add/remove workers on demand (autoscale on queue depth) |
| 🟡 **Burst buffer** | Landing zone (S3 / doc repo) | Fills during produce-spike, drains as the plane delivers; decouples produce-rate from deliver-rate | Effectively unbounded (object store); no tuning per burst |
| 🔴 **Ceiling (not ours)** | Domain APIs / read replicas; SFTP plane / client endpoints | The actual throughput limit. Workers must **backpressure** against it, not overwhelm it | Domains provision replicas; plane parallelism — **outside Conduit's control** |
| ⚪ **Fixed / shared** | Postgres, Redis, Kafka, Kestra | Steady load; checkpoint writes scale with batch rate, events with stage rate — not with raw worker count | Provisioned for steady-state + headroom; scaled slowly, not per-burst |

### 10.3 The capacity model (what it takes to run — honestly)

A specific service count at this fidelity would be **fabricated precision**. The honest deliverable is the *model*, so the number computes itself once the open facts land:

```
Peak workers needed  ≈   (total EoD work in the burst window)
                         ────────────────────────────────────
                         (per-worker throughput)  ×  (burst window length)

  …but CAPPED BY the domain-API / replica ceiling:

Effective throughput  =  min( workers × per-worker-rate ,  Σ domain-replica-rate-limits )
```

**The variables — and where each comes from (all currently open):**
- **Total EoD work** = number of feeds × rows-per-feed × hydration-fan-out. ← needs the **EoD load model (open #4)**.
- **Per-worker throughput** = rows/sec a worker sustains, dominated by hydration batch round-trips. ← needs the **batch-endpoint behavior (open #3)**; per-row N+1 would collapse this number.
- **Domain-replica ceiling** = the sum of each domain's bulk-read rate limit off replicas. ← needs **replica-backing + rate limits (A.4 / open #3)**.
- **Burst window** = the EoD reporting window (e.g. how long after close before reports are due). ← a **product/SLA fact**.

> **The infra takeaway, stated plainly:** Conduit's worker tier is cheap and elastic — you size it to the burst window and autoscale it on queue depth. **But you cannot buy your way past the domain-replica ceiling by adding workers**; past that point, more workers just queue against rate limits (and backpressure protects the domains). So the capacity conversation is really two conversations: *Conduit's elastic tier* (easy, autoscaled, ours) and *the downstream ceiling* (the domains' replica capacity + the plane's delivery parallelism — **the real constraint, and not ours to size**). The most useful thing the infra lead can do early is pair with the domain teams on replica capacity, because that — not Conduit worker count — is what determines whether the EoD burst clears the window.

> **⚠ DEFERRED [D9] — concrete capacity sizing.** The peak-worker count, fixed-tier provisioning, and autoscale thresholds compute from the model above once the **EoD load model (#4)**, **batch-endpoint behavior (#3)**, and **domain replica rate limits (A.4)** are measured. Until then, any service count is a guess. **Owner: 🟦 TECH — pairs with the load-model work.**

---

## 11. Buy vs Build — Substrate vs Differentiator


The right framing is **not** "is there a Conduit we can buy?" (there isn't — no product encodes our domains, entitlements, or decomposition) and **not** "buy vs build" as a binary. It is: **which parts are commodity substrate we should buy, and which are the differentiating layer we must build?** A shrug that defaults to building everything is how the firm got ETL Reimagined; this section exists so the decision is *evidenced*, not defaulted.

### 11.1 The on-prem killer is gone (the fact that changes the prior decision)

The objection that killed the last buy investigation — *"vendors won't let us keep regulated data on our own servers"* — is **out of date as of 2026**. Multiple mature platforms now deploy fully on-prem / self-hosted with no data leaving the firm's control:
- **CloverDX** — self-hosted, deployable on-prem or in any cloud you control; explicitly positioned for regulatory compliance and full data-lifecycle control; commercial (not open-source); license-based pricing (entry ~$18k/yr for 3 DX Units, scales up). Notably, it **already embodies our config-vs-code philosophy** (data-prep UI for business users, visual flows, and Java/Python escape hatch) and our role-layering (developer IDE, business-user wrangler, data-steward interface). *Closest fit to Conduit's philosophy; evaluate as substrate.*
- **Apache NiFi** — open-source, fully on-prem, governance-native (data provenance/lineage and complex routing are core; originally built at the NSA for traceability). **Actively maintained** (2.0 Nov 2024, 2.6 Sept 2025; Java 17, modern UI, Python extensions, Git-based flow registry). Free; cost is operational (JVM/cluster tuning, you own ops). *Strongest open-source on-prem option.*
- **Others** (Informatica, IBM DataStage, Azure Data Factory w/ self-hosted runtime, Airbyte self-hosted) run on-prem/hybrid but are heavier, pull toward a vendor paradigm, and still leave the differentiating layer to build.

> Implication: re-running the buy investigation is **worth it** — the categorical "nothing runs on-prem" answer that drove the build decision no longer holds. But the answer is still not "buy Conduit," because no product has our layer.

### 11.2 The split: what's commodity (buy candidate) vs differentiating (must build)

A bought substrate gives the **engine**. It cannot give the **firm-specific opinionated layer** — that is ~the entire reason Conduit exists. Mapping each Conduit component to the decision:

| Conduit component (design §) | Commodity or Differentiator? | A substrate (CloverDX/NiFi) provides…? | If we build it ourselves anyway, we'd rebuild… |
|---|---|---|---|
| Connector framework — file / API / Snowflake-share / plugin (§4.5.1) | 🟢 **Commodity** | **Yes** — both have rich connector/processor libraries + custom-connector SDKs | A connector framework + every source/sink adapter (large, low-differentiation effort) |
| Transformation runtime + mapping execution (§3.4) | 🟢 **Commodity** | **Yes** — visual mapping, transform execution, code escape hatch | A transformation engine + expression/runtime layer |
| Flow execution + scheduling + retry (§3.5) | 🟢 **Commodity** | **Yes** — flow engine, scheduling, retries (NiFi back-pressure; CloverDX jobs) | A distributed execution engine + scheduler |
| Lineage / provenance plumbing (§3.8) | 🟢 **Commodity** | **Yes** — NiFi provenance is core; CloverDX has lineage | Provenance capture + storage plumbing |
| On-prem deployment / data-residency (constraint) | 🟢 **Commodity** | **Yes** — both self-host fully on-prem | Nothing to rebuild — but this is *the* reason buy is now viable |
| Logical entity model bound to our domains' OAS (§3.2) | 🔴 **Differentiator** | **No** — generic engines have no concept of *our* logical entities or domain binding | Build regardless — the core abstraction; no vendor has it |
| Entity→source binding / read-path routing (Snowflake vs API vs monolith) (§3.3) | 🔴 **Differentiator** | **No** | Build regardless |
| Hydration engine — batched FK-following across slim domains (§3.3) | 🟡 **Mostly differentiator** | **Partial** — generic batch/lookup exists, but FK-hydration-across-our-domains is ours | Build the hydration orchestration; substrate may host the calls |
| Projection / split abstraction (§4.5.2) | 🔴 **Differentiator** | **No** — generic split exists, but the projection-as-unifying-unit is ours | Build regardless |
| Governed transform/template registry + certification (§3.4, §4.1) | 🔴 **Differentiator** | **No** — substrates let you write transforms; they don't impose our open-contribution/governed-admission model | Build regardless — the opacity-elimination core |
| Row-level entitlements + build-without-see (§5) | 🔴 **Differentiator** | **No** — generic RBAC exists; *our* data-entitlement model + data-blind operability does not | Build regardless — the regulated-data core |
| Cross-domain write consistency / outbox+reconciler (§4.5.3, K1) | 🔴 **Differentiator** | **No** — this is *our* decomposition's property | Build regardless |
| Single pane of glass / audit spine over *our* delivery (§3.8) | 🔴 **Differentiator** | **Partial** — lineage ≠ our client-delivery audit; would still build the pane + reconciliation | Build the pane + emitted-vs-confirmed reconciliation |
| Sealed-identity + production sign-off lifecycle (§5.3) | 🔴 **Differentiator** | **No** | Build regardless |

**Read of the table:** the **green** rows (connectors, transformation runtime, execution/scheduling, lineage plumbing, on-prem) are exactly what a substrate provides — and exactly what is *expensive and undifferentiated* to build. The **red** rows are the whole point of Conduit and **no vendor will ever have them**. So buying the substrate **shrinks the build by removing the commodity engine work**, leaving the team's scarce effort for the differentiating layer.

### 11.3 Where a substrate fits in the architecture

```mermaid
flowchart TD
    subgraph BUILD["🔴 Conduit Differentiating Layer — BUILD (no vendor has this)"]
        LEM[Logical entity model + binding]
        PROJ[Projection / split abstraction]
        GOV[Governed transform/template registry + certification]
        ENT[Row-level entitlements + build-without-see]
        K1c[Cross-domain consistency: outbox + reconciler]
        PANE[Single pane of glass / audit spine]
        SIGN[Sealed identity + sign-off lifecycle]
    end
    subgraph SUBSTRATE["🟢 Commodity Substrate — BUY candidate (CloverDX / NiFi, on-prem)"]
        CONN[Connector framework]
        RT[Transformation runtime + mapping execution]
        EXEC[Flow execution · scheduling · retry]
        LIN[Lineage / provenance plumbing]
    end
    BUILD -->|invokes / orchestrates| SUBSTRATE
    SUBSTRATE -->|executes on-prem, data never leaves| INFRA[(Firm-controlled infrastructure)]
```

Conduit's differentiating layer **drives** the substrate: it decides *what* to move and *how it's governed* (our layer), and delegates *the mechanical execution* (connectors, transform runtime, scheduling) to the substrate. Kestra may still orchestrate at the top, or the substrate's own engine may subsume scheduling — that's part of the spike to determine.

### 11.4 The decision must be evidenced — three questions, cheap to answer

Last time, tech shrugged and the default was build (→ ETL Reimagined, 50/50 reception). A shrug defaults to the most expensive option and the one a builder is biased toward. Make it a real decision:

1. **Substrate fit (2-week spike per candidate):** can we build the differentiating layer *on top of* CloverDX's / NiFi's execution engine, or does its paradigm fight our logical-entity/projection model? This is the make-or-break — far cheaper than the months ETL spent, because we're testing "can it be our substrate," not "does it do everything."
2. **3-year TCO:** license (CloverDX ~$18k+/yr, scaling) + ops vs build-everything engineering cost + the **forever-maintenance** of an engine we'd own (the cost a builder systematically under-weights).
3. **Build-shrink:** does buying the substrate remove enough commodity (green-row) work to justify the license + integration friction — or does the impedance mismatch (§11.5) cost more than it saves?

### 11.5 The failure mode of the buy path: impedance mismatch

Buying is not free of risk. If the substrate's model fights our logical-entity/projection abstraction hard enough, we spend more effort bending it than we'd save, **and** we inherit the vendor's upgrade cycle and limits. The spike (Q1) exists to surface this: does the substrate *accelerate* the differentiating layer or *fight* it? A substrate that forces our governed-transform model into its native transform model, or can't express entity→source binding, is a substrate that costs more than it saves.

### 11.6 A note on streaming platforms (Decodable, and the Confluent-license pull)

Decodable is **managed Apache Flink + Debezium**. It is attractive partly because the firm already holds an enterprise Confluent license — but **owning a license lowers cost, not shape-fit**, and "we already pay for it" is the same trap as "it's powerful": the workload, not the procurement, decides the tool. Conduit's dominant workload is **bounded batch hydration**, not unbounded streaming, so Decodable is the wrong shape as a *movement-engine substrate* — the same verdict as Flink (§6), with a management layer on top.

Where it *does* have a place:
- **The future streaming quadrant** — *if* a genuine sub-minute, event-driven requirement materializes (not the 15-minute micro-batch, which stays Kestra-scheduled). Then a Confluent + Decodable/Debezium stack is a legitimately strong answer for *that quadrant only*.
- **Debezium-CDC Snowflake convergence (the near-term angle)** — CDC (Debezium → Kafka → Snowflake) could shrink the ~1-hour Snowflake freshness lag that currently bounds the bulk read path. **This is a layer *beneath* Conduit** (getting fresh domain data *into* Snowflake), a different concern from the movement engine, and one the design already treats as a dependency rather than Conduit's job.

Two risks to price in regardless: **Decodable was acquired by Redis** (roadmap/longevity/repositioning risk — depending a foundational layer on a product mid-absorption), and its **cloud-first deployment** model — the BYOC mode must be verified to keep regulated data fully under firm control before it clears the on-prem constraint that ended the last buy investigation. A SOC2/HIPAA/GDPR badge is *not* the same as "our data never touches their servers."

> **Net:** not a Conduit substrate (wrong shape). A candidate for a future streaming quadrant and, more concretely, for the Snowflake-convergence pipeline beneath Conduit — gated on the same on-prem verification and now also on acquisition risk. Recorded here because the Confluent-license pull is strong and the shape-not-availability reasoning needs to be on the record for the next person who proposes it.

 Default recommendation: **buy the commodity substrate, build the differentiating layer on top** — CloverDX and NiFi are the substrate candidates; on-prem is now viable. Gate the decision on the three §11.4 questions, especially the per-candidate fit spike. **Owner: 🟦🟨 BOTH — tech runs the spikes and TCO; product/leadership owns the buy decision. Do not let this default to build by inaction.**

> **Note on CloverDX:** it looks strikingly close to Conduit's philosophy (config-vs-code split, role-layering, on-prem, regulated-data focus). That is a strong signal to evaluate it seriously as the substrate — but it is **not** Conduit: it still lacks our logical entity model, our entitlements, our projection/consistency model, and our domain binding. The closeness means it may be an *excellent* substrate (less impedance mismatch), not that it replaces the build.

---

## 12. Testing Strategy

Testing comes in **two distinct flavors with two different owners** — and naming that split is what shows this isn't an untestable system:

1. **Testing the platform** — does Conduit's engine work? *(Owner: core platform team + QA.)*
2. **Testing a flow** — did *this config* do what its author intended? *(Owner: the flow author, self-service, in the tool — the **dry-run** capability.)*

Flavor 2 is not a nice-to-have. It is **load-bearing for the self-service model**: without author-run flow testing, QA/platform becomes the bottleneck for every config, and the team-scaling thesis dies. A capability missing from *every* tool today.

### 12.1 The config-driven design is a testing gift (lead with this)

Because everything is **declarative config + named pure transforms** (not opaque code), Conduit is far *more* testable than what it replaces:

- **Named transforms are pure functions** → unit-testable in isolation, deterministic, no I/O to mock. Certification can **require test coverage as an admission gate**. (Contrast: ETL's if-else swamp can't be unit-tested — you can't isolate a branch buried in a 2,000-line job.)
- **Configs are declarative data** → **statically validatable** before any run: does the flow reference real entities? valid joins? existing (certified) transforms? a permitted destination? A whole class of errors is caught at author-time, not runtime.
- **Configs are comparable** → **golden-master / regression testing is natural**: re-run a flow against fixed input, diff against known-good output. **The migration semantic-parity harness and the regression harness are the same machinery** — testing infra built once, used twice.

### 12.2 The test pyramid (adapted to a config-driven, data-blind, failure-centric platform)

```mermaid
flowchart TD
    subgraph PYR["Test pyramid"]
        direction TB
        E2E["🔺 End-to-end / failure-injection<br/>(few, high-value)"]
        INT["🔷 Integration<br/>(engine + real substrate + contract tests vs domains/plane)"]
        FLOW["🟩 Flow validation<br/>(static config checks + dry-runs — SELF-SERVICE, the wide base for authors)"]
        UNIT["🟦 Unit<br/>(named transforms = pure functions; binding/projection logic)"]
    end
    UNIT --> FLOW --> INT --> E2E

    subgraph SPECIAL["Cross-cutting test concerns unique to Conduit"]
        DB[Data-blind testing:<br/>synthetic/masked for non-entitled;<br/>entitled validation gated separately]
        FAIL[Failure-path suite:<br/>kill-mid-hydration→resume;<br/>fail-one-projection→reconciler;<br/>corrupt-inbound→quarantine]
        CONTRACT[Contract tests vs<br/>domains / SFTP plane:<br/>catch uneven-platform drift]
    end
    E2E -.includes.-> FAIL
    FLOW -.governed by.-> DB
    INT -.includes.-> CONTRACT
```

- **Unit (widest, cheapest):** every named transform; binding-layer and projection logic. Pure functions → trivial to test, required for certification.
- **Flow validation (the self-service base for authors):** static config validation + dry-runs (see §12.3). This is where flow authors gain independence.
- **Integration:** the engine against a **real substrate** (CloverDX/NiFi, if bought) and **contract tests against the domains and the SFTP plane** — this is how you catch the "uneven platform adoption" meta-risk early (does a domain's bulk-write actually honor our idempotency key? does the plane echo our correlation id?). Contract tests are the test-equivalent of the co-design contracts in Appendix A.2.
- **End-to-end / failure-injection (few, high-value):** full produce→land→announce→deliver→confirm paths, *with deliberate failure injection.*

### 12.3 The dry-run feature (Flavor 2, the product capability)

What flow authors can do in the tool, before a config ever touches production:

| Dry-run capability | What it proves | Data-visibility mode |
|---|---|---|
| **Static validation** | Config is well-formed: real entities, valid joins, certified transforms exist, destination permitted | No data needed |
| **Shape/mapping dry-run** | The output *structure* and *mapping logic* are correct (right columns, right routing, right transforms applied) | **Synthetic or masked** — for the non-entitled author (Maya) |
| **Sample dry-run on real data** | Actual *values* are correct end-to-end | **Entitled only** (Dev) — gated, separate step |
| **Split/projection dry-run (ingress)** | A file splits to the right projections → right domains | Synthetic/masked shape |
| **Failure dry-run** | The flow behaves correctly under injected failure (partial hydration, bad row) | Synthetic |

### 12.4 Why the permutation explosion stops requiring manual testing

**Today's manual-heavy ETL testing is not over-testing — it is the *rational* response to ETL's design**, and that distinction matters. ETL allows effectively infinite permutations *of opaque imperative logic*: N clients × M custom code blocks, each a unique path. **You cannot automate the verification of logic you cannot introspect**, so every pipe becomes a unique snowflake verified by hand, and the manual burden scales with the number of pipes. That is the correct strategy *for that architecture*.

Conduit changes *what testing means* by changing what a pipe *is*:

| | ETL (today) | Conduit |
|---|---|---|
| A pipe is… | unique, opaque imperative code | a **composition** of certified, named primitives |
| Permutations are… | combinatorially explosive **and individually opaque** | compositional over a **small, finite set** of tested parts |
| To verify a pipe you… | **read and manually test** its unique logic | confirm it composes **already-tested** parts + static validation |
| Manual burden… | **scales with number of pipes** | **does not scale with number of pipes** |

The mechanism: you don't test "RJ's pipe" as a unique artifact. You test — **once, automatically** — that `scale_decimal` is correct, that the Positions template is correct, that the mapping engine applies a mapping correctly, that a join/split spec executes correctly. RJ's pipe is then a *composition* whose correctness follows from its independently-tested parts plus a static check that the composition is well-formed. **The permutation explosion is covered by automation, not by hand**, because the permutations are compositions of already-verified primitives rather than N×M unique logic paths.

**This is the opacity-elimination thesis pointed at testing:** you cannot automate verification of opaque logic; you *can* automate verification of named, pure, composable primitives. Conduit's reason to exist is the same thing that makes it automatable.

**What this means for the QA team — stated carefully:**
- **Manual effort shifts; it does not vanish.** It drops from *verifying every pipe* to **(a) exploratory testing** the QA head deems valuable and **(b) entitled-data validation** (a human confirming real values on sensitive feeds — required by the entitlement model, §5). Both are real, respected roles.
- **The manual-test burden stops scaling with pipe count** — the key win. Onboarding the 200th client doesn't add a 200th bespoke manual pass; it adds a composition of already-tested parts.
- **This is enforced, not hoped:** the certification gate (§12.1, §4.1) **requires test coverage as a condition of admission** — an untested transform or template *cannot enter the library*. So "a pipe is a composition of tested parts" is structurally guaranteed; it is not possible for an untested primitive to be in a production flow.

> **The honest claim** — *not* "we'll never manually test Conduit" (that overclaims and invites a counterexample): **Conduit is designed so the permutation explosion is covered by automation rather than by hand, because every pipe composes independently, automatically tested primitives whose coverage is enforced at certification. Manual testing is no longer the per-pipe correctness mechanism; it is reserved for exploratory work and entitled-data validation, and its burden no longer scales with the number of pipes.**

### 12.5 The twist QA will find first: testing a data-blind system

> **Her first question will be: "how do you test a system whose operators can't see the data?"** It's the collision between data-blind operation (§5) and the fact that testing wants to verify data. The answer, designed in (not bolted on): dry-runs have **two modes mapping to the two entitlement tiers** — non-entitled authors validate *shape, mapping, routing, structure* on **synthetic/masked** data; **entitled validation** on real values is a separate, gated step. Same split as the audit pane (§5.1). This is the proof the system was designed *with* the entitlement model, not against it.

### 12.6 Failure-path testing is first-class (the design is the test backlog)

Conduit's design is *about* failure (checkpoint, replay, partial-delivery, cross-domain consistency, quarantine), so failure testing is deliberate, not bolted on. The failure suite is **enumerable directly from the design** — every risk and QA finding is a test case:

- Kill a worker mid-hydration → verify resume-from-checkpoint, no re-fetch of cached entities, no data loss.
- Fail one projection of a cross-domain write (K1) → verify outbox retry-to-convergence and that the reconciler surfaces an incomplete ingest.
- Resume after Redis cache eviction → verify graceful re-fetch (correctness preserved, performance degraded).
- Replay a partially-delivered egress feed → verify idempotency, no duplicate client delivery.
- Corrupt/reorder an inbound file → verify quarantine + alert, **never** silent mis-map into a domain.
- Domain bulk endpoint throttles/fails → verify backpressure, no domain melt.

> **Point QA at Appendix C.** The adversarial Principal-QA review is *already a failure-test backlog* — QA-1 through QA-10 are test scenarios with expected behaviors. The risk register (§8) is a second source. The system was pressure-tested for failure modes at design time; the test suite operationalizes that list.

### 12.7 What to tell the Head of QA, in one breath

> *"Testing is designed into the model at two layers. The platform itself gets a normal pyramid — but **richer than usual**, because config-driven design makes transforms unit-testable and configs statically validatable, and our migration parity harness doubles as the regression harness. Separately, **flow authors test their own configs via dry-runs** in the tool — self-service, so QA isn't the bottleneck for every flow. We've already solved the hard part — testing without exposing regulated data — with synthetic/masked dry-runs for non-entitled authors and gated entitled validation for real values. And failure testing is first-class: our design enumerates the failure modes, so the failure suite writes itself from the risk register and the QA review."*

> **⚠ DEFERRED [D10] — dry-run synthetic-data generation.** How synthetic/masked test data is generated for shape dry-runs (schema-derived synthetic? masked production samples? per-entity fixtures?) is a build-time refinement. The *principle* (data-blind authors test on non-real data; entitled validation is separate and gated) is the shaping decision. **Owner: 🟦🟨 BOTH — QA defines adequacy, tech builds generation.**

---

## 13. Presentation Layer — Branded Reports & Dashboards

Today's feeds are flat CSV. If the firm wants **pixel-perfect branded reports** (executive PDFs) or **dashboards** (Tableau / Power BI / Cognos / Jasper), the question is whether Conduit needs to change. **It does not need a core change** — because of a boundary locked early: **Conduit owns *movement*, not *presentation*.** Rendering attaches at the edge, never woven into the engine. Two patterns, both clean:

### 13.1 Pattern A — Conduit feeds a reporting tool (zero engine change)
The BI/reporting layer lives **downstream** and reads from a data source Conduit populates (most naturally Snowflake, or a landed dataset). Conduit's job ends at *"the right, entitled data is in the right place"*; the BI tool renders from there. **Conduit doesn't even know rendering exists** — the destination just happens to be a table/dataset a BI tool reads. This is the standard warehouse-feeds-BI split and the natural home for executive dashboards. Connects directly to the Snowflake read path (§3.3, §11.6): the warehouse is the natural feed for BI.

### 13.2 Pattern B — Conduit produces the rendered artifact (a contained addition)
The file-delivery case: a branded **PDF** statement pushed to a client's SFTP, exactly like today's CSV but rendered. Rendering happens *inside* a flow: **assemble data → render to PDF via a template → land → deliver.** What's new is narrow — **one stage type** (a `render` step taking assembled data + a report template → PDF) and **one artifact format** (PDF). Everything else — delivery, checkpointing, entitlements, audit, the SFTP-plane handoff — is **unchanged**: a PDF lands and delivers exactly like a CSV. The renderer (Jasper/Cognos/etc.) integrates as a render-stage, not an engine change.

### 13.3 The discipline: presentation-only, or opacity returns
A report template *is logic* (conditional formatting, computed fields, sub-reports, embedded queries). The boundary that keeps branded reporting clean:

> **The template controls *presentation only* — layout, branding, formatting. All data assembly and computation stay in Conduit's governed flow (entities, joins, named transforms). The renderer receives already-correct, already-entitled data and only makes it pretty.**

Blur this and you recreate the report-gen disease in a new tool: *"why does the executive PDF show that number?"* → *"go read the Jasper template's embedded SQL."* Hold it and rendering stays governed.

### 13.4 The non-negotiable: entitlement is enforced before rendering
Data handed to the renderer must **already be entitlement-filtered by Conduit's binding layer.** The renderer must **never** decide which client sees which rows. If a BI tool (Pattern A) runs its *own* row-level security against the warehouse, that's a **second entitlement system to keep in sync** — and divergence is a leak. Enforce entitlement once, in the data layer Conduit controls; the renderer only ever sees already-permitted data. (A point in favor of Pattern A reading from Snowflake only after the row-level-entitlement migration lands — same dependency as the rest of the read path.)

### 13.5 Why this slots in cleanly (and what it validates)
A whole category of future capability — branded reports, dashboards, whatever rendering tech comes next — attaches **at the edge without touching the core**, precisely because of the movement-vs-presentation boundary. That's the payoff of boundary discipline showing up again: the engine stays focused on movement; presentation is downstream (A) or a pluggable stage (B); entitlement and computation never leak into the renderer.

> **⚠ DEFERRED [D11] — rendering tool + pattern selection.** Which rendering tech (Tableau/Power BI for dashboards via Pattern A; a PDF engine like Jasper for delivered branded files via Pattern B) and per-use-case pattern choice are build-time decisions. The *shaping* decisions — rendering attaches at the edge, presentation-only templates, entitlement-before-rendering — are locked here. **Owner: 🟦🟨 BOTH — product defines the report experience; tech selects the renderer and integration pattern.**

---

## 14. Conduit as a Platform — Integration Tiers for Foreign Tools

Once Conduit is mature, other systems will want to integrate with it rather than be replaced by it. This is the difference between a *tool* (Conduit does the work) and a *platform* (Conduit is the **spine** — orchestration, governance, observability, delivery — and the work may be done by Conduit *or* by systems that conform to its contracts). The design already points here: the connector contract, the event spine, the uniform delivery handoff, and the plugin model are the seams a foreign tool plugs into. This section names that and sets the discipline.

**Core idea: Conduit becomes a set of contracts, and "Conduit-native" is just the reference implementation of those contracts.** A foreign tool conforms to whichever contracts it wants and ignores the rest. That is the definition of a platform — and a genuine maturity milestone, not a feature.

### 14.1 The four pluggable layers (a tool may plug into any one independently)

1. **Event / observability spine — easiest, highest-value, open first.** A foreign tool that emits the **same correlation-id-tagged lifecycle events** becomes visible in the single pane of glass. "What did this client receive?" then answers across *both* Conduit-native flows and the foreign tool's flows. Costs the tool almost nothing (emit events to a schema); extends Conduit's most valuable capability over systems Conduit doesn't even run. The tool keeps doing its thing; Conduit just *sees* it.
2. **Orchestration — Conduit drives, the tool executes.** The "build document-moving jobs in Conduit, delegating to my own system" case. Conduit owns flow definition, scheduling, checkpointing, governance, audit; the work is **delegated to the foreign tool via a connector.** The author gets the config-driven, governed, observable experience; the execution is the foreign tool's. This is the connector model pointed *outward* — the foreign tool is just another connector ("delegate to an external execution engine" instead of "talk to a domain API").
3. **Delivery layer.** A tool with its own data assembly uses Conduit's planes / retry / confirmation — produce → land → announce → Conduit delivers. Or just the **notification** layer (route alerts per config) without anything else.
4. **Presentation layer (§13).** A tool feeds Conduit's rendering or uses Conduit-governed templates.

### 14.2 The trap: guarantees are only as strong as the foreign tool's conformance

The moment a foreign tool plugs in, Conduit's governance and guarantees are only as strong as that tool's conformance — **and Conduit does not control the tool.** This is the *uneven-platform-adoption* meta-risk (Appendix A) turned **outward**, and worse, because the tool is external:

- **Opacity re-enters through the black box.** A delegated foreign tool is, from Conduit's view, opaque. *"Why does this client's document look like that?"* → *"read the foreign tool's code"* — the exact disease Conduit exists to kill, now *outside* governance. Free delegation punches a hole in the opacity guarantee.
- **Entitlements.** A foreign tool moving regulated data must honor the **same** row-level entitlement model. Its own model (or none) is an unauditable leak vector. Hardest conformance requirement, non-negotiable.
- **Guarantees become conditional.** Checkpoint/replay, audit, no-loss delivery are guarantees *for Conduit-native flows*. A foreign tool that plugs into orchestration but checkpoints improperly breaks resume-on-failure — and the user may not know which guarantees they actually have.

### 14.3 The discipline: tiered conformance with explicit guarantee labels

| Tier | Bar | Guarantees | Label in audit record |
|---|---|---|---|
| **Observe-only** (emit events) | Lowest — emit correlation-id events to schema | None claimed; black box you can *see* but not vouch for | "visible — not guaranteed" |
| **Delegated execution** (orchestration → tool) | Must conform to execution + checkpoint + **entitlement** contract | Full *iff* conformant; else explicitly best-effort | "delegated-conformant" *or* "orchestrated — not guaranteed" |
| **Full conformance** (certified connector) | Same certification as a native connector | Full guarantee set | "trusted / native-equivalent" |

**The label is load-bearing.** Every flow's audit record must state **which guarantees it actually carries** — because the failure mode is a user *believing* they have checkpoint/replay/entitlement guarantees when the foreign tool silently doesn't. Never let a tool **inherit guarantees it doesn't provide.** Open observe-only widely (near pure upside); gate delegated and full conformance hard.

### 14.4 The two lines that never bend

- **Opacity:** delegated work is a black box — it must be *labeled* as such; it must never silently masquerade as governed.
- **Entitlements:** a foreign tool touching regulated data honors the same row-level model, enforced and auditable, or it does not touch regulated data. No exceptions.

### 14.5 The platform model is the political off-ramp

This framing also wins the adoption game. Incumbent tool owners (the ETL-owner resistance pattern) get an off-ramp that isn't surrender: *"keep your tool — emit our events, plug into our orchestration — and get the single pane of glass and governance for free."* That converts **"Conduit replaces you"** (zero-sum, fought) into **"Conduit makes your existing tool better"** (positive-sum, adopted). Absorb-by-replacement creates enemies; absorb-by-integration creates users. **The platform framing is both the technical maturity milestone and the political solvent.**

> **⚠ DEFERRED [D12] — foreign-tool conformance certification.** The concrete certification process for each tier (what an observe-only schema contract requires; how delegated-execution checkpoint/entitlement conformance is verified; what full-connector certification demands of an external system) is a maturity-stage build-out. The *shaping* decisions — Conduit-as-contracts, four pluggable layers, three conformance tiers with explicit guarantee labels, and the opacity/entitlement lines that don't bend — are locked here. **Owner: 🟦🟨 BOTH — product owns the partner/adoption model and guarantee-labeling policy; tech owns the conformance mechanics.**

---

## Appendix A — Open Items & External Dependencies

The technical design is largely coherent. The dominant remaining risk is **integration against a platform being built unevenly by teams Conduit does not control.** Most items here are facts to extract or contracts to co-design, not design questions.

### A.1 Blocking facts to extract

**Owner key:** 🟦 **TECH** = internal/implementation, invisible to the business · 🟨 **PRODUCT** = needs business/client/operating-model judgment · 🟦🟨 **BOTH** = product frames the requirement, tech designs the mechanism.

| # | Item | Owner | Decides |
|---|---|---|---|
| 1 | Snowflake row-level entitlement migration: **owner + committed quarter** | 🟦 TECH | Phase-2 timing. Currently "end of year at latest," low confidence, no named owner. Phase 0 removes the *architecture's* dependence; the *program* still needs the date owned. (Cross-team tech/program, not product.) |
| 2 | Where row-level client entitlement **physically executes today** | 🟦 TECH | Monolith DB / feeds code / mix? If in code, it's the highest-stakes instance of the opacity disease and must become declarative + named + testable + auditable. |
| 3 | Do slim domains expose **batch / bulk-by-ID hydration endpoints**? | 🟦 TECH | If only single-entity lookups exist, N+1 is unavoidable and EoD bulk feeds can't scale. The hydration engine is dead on arrival without batch-by-ID. **Most urgent.** |
| 4 | **EoD bulk load model** (back-of-envelope) | 🟦 TECH | One real report as API fan-out → total calls / concurrency / window. One hour, no cooperation needed. Picks the routing default; converts the "no degradation" assumption into a signed decision. |
| 5 | **Config-vs-computation ratio** | 🟦🟨 BOTH | Product/ETL-PO can classify the 3 worst onboardings by *intrinsic nature* (mapping vs computation) from client-requirement knowledge; tech instruments the real ratio in production. Decides self-service-UI investment + isolation weight. |
| 6 | **Scenario-1 grade: ops vs audit** | 🟨 PRODUCT | Is "what did the client receive" a customer-service answer (ops) or a regulatory/audit record? A business/compliance call. Sets retention/immutability/access-control on the event spine; not retrofittable. |
| 7 | Do domain **bulk-write APIs accept caller-supplied idempotency keys**? | 🟦 TECH | The entire ingress no-loss / no-duplicate guarantee (outbox + retry) rests on the domain deduping on Conduit's projection key. Mirror of the SFTP-plane idempotency ask. If absent → ingress-blocking, same category as batch-read endpoints (#3). |
| 8 | Do receiving domains **tolerate temporary cross-boundary dangling references**? | 🟦🟨 BOTH | Tech/domain-design decides what's *possible*; product/business decides what's *acceptable* (can a downstream consumer see an order before its account?). Firm-wide decomposition decision, surfaced by K1. |

### A.2 Contracts to co-design now
- **SFTP plane event/handoff contract** — checksum-verify-before-send, idempotency key, correlation id echoed in completion event, guaranteed completion event, ready-vs-confirmed reconciliation. Co-design before it sets.
- **API Hub contract** — third-party proxy semantics for inbound/outbound external calls (in early development).
- **Domain schema-contract maturity** — OAS-in-CICD/Kong is sufficient for shape, binding, and detect-and-propose schema evolution. It does **not** carry semantics, field-level sensitivity classification, or cross-domain join relationships.

### A.3 Catalog gaps (Conduit's needs specify the future data catalog)
OAS is an *API contract*, not a *data catalog*. Where Conduit encodes these as a stopgap, **mark them explicitly as catalog-bound** so Conduit doesn't become the firm's semantic layer by accretion.
- **Field-level sensitivity classification** — detect-and-propose can surface a newly added field that must never reach a client; OAS won't flag it. Push for classification in the contract; require sensitivity sign-off in review.
- **Cross-domain join relationships** — which entities join to which, on what keys. Tribal today (canned queries, join-pipes, authors' heads). Needed so users can *discover* joinable entities and the engine can *reject* wrong-key joins (a silent wrong join on financial data = plausible garbage, the catastrophic-correctness failure). Hold as a governed valid-relationship registry stopgap.
- **Semantics beyond shape** — enumerations, meaning, business rules the OAS type doesn't capture.
- **Replica-backing declaration** — see A.4.

### A.4 The replica-backing risk (sharpest instance of the meta-risk)
Bulk read APIs are *"highly encouraged"* to be sourced from **read replicas, not operational stores.** This is the property the entire bulk-hydration safety model rests on, it is **invisible to Conduit at runtime**, and "encouraged" guarantees non-compliant stragglers that surface only at the first real EoD burst — a year-end-close incident. Harden with defense in depth:
1. **Prevent** — make replica-backing a Kong/CICD certification gate; a bulk endpoint isn't published unless it declares replica-backing.
2. **Detect** — declare replica-backing as catalog metadata so Conduit can refuse / reroute / alert on non-replica-certified bulk endpoints.
3. **Contain** — per-domain rate-limiting, backpressure, concurrency caps in the hydration engine regardless, so a misconfigured endpoint degrades gracefully instead of being weaponized.

---

## Appendix B — Deferred-Decisions Register

Consolidated index of every `⚠ DEFERRED` flag, for tracking. Revisit when the design has more fidelity. **Owner:** 🟦 TECH · 🟨 PRODUCT · 🟦🟨 BOTH.

| ID | Section | Question | Owner | Leaning |
|---|---|---|---|---|
| **D1** | §4 | Edit tiering — do safe declarative edits stay self-service while structural edits escalate? | 🟦🟨 BOTH | Yes, tier boundary TBD (product: who *should* self-serve; tech: how to gate) |
| **D2** | §4 | Template library growth — can private forks be promoted back to blessed templates? | 🟨 PRODUCT | Likely yes (blessed→fork→re-bless) — an operating-model choice |
| **D3** | §5.3 | Sign-off inheritance — does a feed inherit a blessed template's certification, with sign-off only on drift? | 🟦🟨 BOTH | Elegant if inherited (product: accountability policy; tech: mechanism) |
| **D4** | §5.3 | Sign-off expiry — sign-once vs periodic re-validation | 🟨 PRODUCT | Sign-once + live entitlement re-check — likely a compliance call |
| **D5** | §5.3 | Sealed-identity scope — one identity vs per-domain/per-sensitivity-tier | 🟦 TECH | TBD (blast radius) — now a security item |
| **D6** | §4.5.2 | *(superseded — see split grammar D7 / consistency K1)* | — | — |
| **D7** | §4.5.2 | Split selection grammar — positional / named / row-predicate / one-to-many | 🟦🟨 BOTH | Projection abstraction holds; product confirms which split *shapes* clients actually require; tech builds the grammar |
| **D8** | §9.4 | Flow-team boundaries (by domain/client/business-line) + review board: single vs federated | 🟨 PRODUCT | Shape recommended (1 platform team + many stream-aligned flow teams); exact cut is org-design |
| **D9** | §10.3 | Concrete capacity sizing — peak worker count, fixed-tier provisioning, autoscale thresholds | 🟦 TECH | Computes from the §10.3 model once load model (#4), batch-endpoint behavior (#3), and replica rate limits (A.4) are measured; any number before that is a guess |
| **D10** | §12.6 | Dry-run synthetic/masked test-data generation (schema-derived / masked samples / fixtures) | 🟦🟨 BOTH | Principle locked (data-blind authors test on non-real data; entitled validation gated separately); generation mechanism is build-time |
| **D11** | §13 | Rendering tool + pattern selection (BI dashboards via Pattern A; branded PDFs via Pattern B) | 🟦🟨 BOTH | Shaping locked (rendering at the edge, presentation-only templates, entitlement-before-rendering); tool + per-use-case pattern are build-time |
| **D12** | §14 | Foreign-tool conformance certification per tier (observe-only / delegated / full) | 🟦🟨 BOTH | Shaping locked (Conduit-as-contracts, 4 pluggable layers, 3 tiers with explicit guarantee labels, opacity/entitlement lines); certification mechanics are maturity-stage |

**Keystone (not deferred):**

| ID | Section | Decision | Owner | Conduit default / status |
|---|---|---|---|---|
| **K1** | §4.5.3 | Cross-domain ingest consistency | 🟦🟨 BOTH | Outbox + idempotent writes + retry + reconciler. Firm must ratify domain dangling-ref tolerance + saga-need. **Refused for deferral on the record.** |
| **K2** | §11 | Substrate buy vs full build | 🟦🟨 BOTH | Default: buy commodity substrate (CloverDX/NiFi, on-prem now viable), build differentiating layer on top. Gate on 3 evidence questions + per-candidate fit spike. **Must not default to build by inaction.** |

**Open questions surfaced in review (need a fact or a confirmation, not a design session):**

| ID | Section | Question | Owner | Status |
|---|---|---|---|---|
| **C-ARCH1** | C.1 | Confirm logical entity has symmetric read/write shape across all domains | 🟦 TECH | **Assumed yes** — confirm with domain leads |
| **O-1** | C.1 (ARCH-5) | Any freshness/latency requirement for *ingesting* data, or is best-effort batch acceptable? | 🟨 PRODUCT | **Assumed best-effort batch** — confirm |
| **O-2** | C.2 (QA-2) | Inbound file identity (resend vs correction). **First: how does ETL solve this today?** | 🟦🟨 BOTH | Open — product/ETL-PO knows the client-resend *behavior expected*; tech defines the key |
| **O-3** | C.2 (QA-3) | Row validity under split — per-row-whole vs per-projection | 🟦🟨 BOTH | Open — product: is a partially-valid row acceptable to clients/domains; tech: recommend per-row-whole default |

**Gaps surfaced by the Scenario Playbook (storyboard pressure-test):**

| ID | Gap | Owner | Note |
|---|---|---|---|
| **SG-1** | Template bootstrapping — blessed library starts empty; first client of a report type bears author+certify cost | 🟦🟨 BOTH | "Standard box is trivial" holds only *after* the library seeds; early onboardings are heavier (look like custom builds) |
| **SG-2** | Destination prerequisite — a new client's SFTP/destination profile must exist before a feed can ship | 🟦 TECH | Implicit onboarding step (plane/registry); not Conduit's but blocks the flow — sequence it |
| **SG-3** | Inbound file recognition/routing — which feed/inbound-contract does an arriving file belong to? | 🟦 TECH | Distinct from file-identity (O-2); needs filename-pattern / manifest / content-sniff model |
| **SG-4** | Ingress reprocessing/replay — reprocess a quarantined/corrected inbound file safely | 🟦 TECH | Egress replay designed; ingress replay was not — needs retained original + idempotent re-run |
| **SG-5** | Certification SLA / expedited path — review board must not become the new bottleneck on client deadlines | 🟦🟨 BOTH | Governance-vs-deadline tension; consider provisional/tiered certification |
| **SG-7** | Feed prioritization / QoS under EoD contention — what runs first when capacity is finite | 🟦🟨 BOTH | Regulatory feed must not queue behind a nice-to-have; no prioritization model yet (SG-6/audit-retention folds into #6) |

### B.1 Focused list for the ETL Product Owner

The ETL PO (5+ years on the tool, strong Conduit advocate) is the single best source for the product-side and prior-art questions. Hand him exactly this set — all are things he can answer from ETL experience and client knowledge:

1. **Scenario-1 grade (#6 🟨):** when a client disputes what they received, is answering it a customer-service nicety or a regulatory/audit obligation? (Sets how we build the audit store.)
2. **Inbound file identity (O-2 🟦🟨):** how does ETL handle a client *resending* a file today — a corrected version vs an accidental duplicate? What's the expected behavior? (Prior art we should not reinvent.)
3. **Ingress freshness (O-1 🟨):** do any inbound feeds have a "must land within X of arrival" requirement, or is batch-on-schedule fine for everything inbound?
4. **Row validity under split (O-3 🟦🟨):** if part of a client's file row is malformed, do clients/domains expect the good part to still flow, or should the whole row be held?
5. **Config-vs-computation (#5 🟦🟨):** walk the 3 most painful historical onboardings — for each piece of client-specific behavior, was it *mapping* (rename/reformat/select) or *computation* (a calculation/conditional)? (Sizes how self-service Conduit can be.)
6. **Template promotion & edit tiering (D2/D1 🟨):** who *should* be able to build/modify feeds freely vs who needs a review gate? How does ETL think about that today (vs its current no-entitlements free-for-all)?
7. **Sign-off & accountability (D3/D4 🟨):** who is accountable for approving a feed to send sensitive client data to production, and how often (if ever) should that be re-attested?

---

## Appendix C — Adversarial Design Review (two personas)

This review was conducted on the full design by two reviewer personas. Findings are classified **RESOLVED** (fixed in-doc, with the resolution noted) or **TRACKED** (a genuine hole; what's needed to fill it is recorded). IDs are `ARCH-n` (Principal Architect: structural/conceptual) and `QA-n` (Principal QA: failure modes, races, scale).

### C.1 Principal Architect pass — structural & conceptual holes

**ARCH-1 — "Logical entity" is overloaded across two contradictory roles. (ASSUMPTION — confirm)**
On egress, a logical entity is a *read* contract (the shape a domain exposes). On ingress, the same entity name is a *write* target. A domain's read shape and write shape are not *guaranteed* identical.
*Decision (to confirm with domain leads):* **assume the logical entity has the same read and write shape** — the published OAS entity shape is symmetric. The binding layer treats one entity shape per direction. ⚠ **Confirm this holds across domains; if any domain's write-contract differs from its read-contract, the binding layer needs a separate write-shape for that entity.**

**ARCH-2 — Canonicalization on ingress has no home in the transform governance. (RESOLVED in-doc)**
Custom ingress maps external→logical, but the doc never states that the *canonical target shape* is the domain's published write-contract, making "is this mapping correct?" answerable. Resolved: ingress maps to the **domain's published entity write-contract** (pending ARCH-1's symmetry confirmation), and the mapping is validated against it at author time — the same "validate against the contract" discipline as egress. *(Captured in §4.5.2 and ARCH-1.)*

**ARCH-3 — The "one engine for all four boxes" claim is asserted, not demonstrated for ingress. (RESOLVED in-doc)**
Egress is gather/join; ingress is scatter/fan-out. These are genuinely different dataflow shapes, so "same engine" needed justification. Resolved: the **projection abstraction** (§4.5.2) is the unifying unit — egress composes projections inward (join), ingress emits projections outward (split). The engine operates on projections in both directions; direction is a property of the connector, not a different engine. The claim now has a mechanism behind it.

**ARCH-4 — No model for the inbound *trigger*. (TRACKED)**
Egress is largely scheduled (Kestra cron / EoD). Ingress is often **event-driven** — a file *arrives* and must be picked up. The doc's orchestration story (Kestra-scheduled) doesn't address "react to an arriving file." File-arrival is a different trigger model (watch a landing zone / SFTP / S3 event → start a feed) than time-scheduled.
*What's needed:* define the ingress trigger model: landing-zone/S3 event notification → Kestra trigger. This is a real component the doc omits. **Fill: add an ingress-trigger subsection; Kestra supports event/webhook triggers, so it's likely a config pattern, not new infra — confirm and document.**

**ARCH-5 — The 15-minute near-real-time requirement is now pinned: outbound only. (RESOLVED + new open question)**
*Decision:* the 15-minute freshness requirement applies to **egress (outbound delivery) only** — fresh data delivered to a client every 15 minutes. These feeds read via the **federation / domain-API path** (fresh), not Snowflake (too stale for 15-min). It is a scheduled micro-batch (Kestra cron), not streaming.
⚠ **New open question (ingress freshness):** are there any **freshness/latency requirements for *ingesting* data** — must inbound data land in domains within some bound of arrival, or is best-effort batch acceptable? Currently assumed best-effort batch on ingress. Confirm. *(Tracked as O-1.)*

**ARCH-6 — Transform-level sandbox (the hard isolation problem) has no chosen mechanism. (TRACKED — known-deferred, restated)**
§3.5 names two isolation problems and says transform-level is "harder," but no mechanism is selected, and it's on the EoD hot path. This is the largest unresolved *technical* design item (distinct from the org-facts in Appendix A). A 50M-row batch invoking a sandboxed transform per row cannot pay a process-boundary cost per invocation.
*What's needed:* a transform-isolation mechanism decision (in-process-with-resource-limits vs WASM/sandboxed-runtime vs batch-level isolation) — and it depends on the config-vs-computation ratio (how many transforms, how hot). **Fill: dedicated design session once the ratio is known; tracked as the top open technical item.**

**ARCH-7 — Two Postgres roles risk becoming one database by accident. (RESOLVED in-doc)**
Postgres appears as (a) checkpoint cursor store, (b) audit projection store, (c) ingress outbox, (d) transactional-outbox for events. The doc must not let these silently become one schema with four mutabilities. Resolved by noting here: these are **logically distinct stores with distinct retention/mutability** even if physically co-located early; the audit projection is append-only and long-retained, the checkpoint cursor is mutable and reaped, the outboxes are short-lived work queues. *(Cross-reference §3.6 and §3.8; flagged so a future implementer doesn't collapse them.)*

**ARCH-8 — The "blessed template re-validation on domain schema change" loop is unhandled. (TRACKED)**
Detect-and-propose handles a feed when a domain adds a field. But a **blessed, certified template** references a domain entity shape; when that domain changes its OAS, the blessed template may now be invalid or incomplete — and it was *certified against the old shape*. Who re-certifies blessed templates when their underlying entity contract drifts?
*What's needed:* a template-revalidation trigger: domain OAS change → flag all blessed templates referencing that entity for re-certification. Mirror of D3 (sign-off binding to version) but for the *upstream* contract, not the feed's own edits. **Fill: extend the detect-and-propose mechanism to template certification; design-time, tractable.**

### C.2 Principal QA pass — failure modes, races, scale

**QA-1 — Outbox relay + at-least-once = the reconciler must distinguish "slow" from "stuck." (RESOLVED in-doc)**
The ingress reconciler checks "all N projections confirmed by deadline." But retry-to-convergence means a projection can be legitimately *in-flight past the first deadline*. If the reconciler alerts on "not done by deadline," it will false-alarm on healthy-but-slow retries. Resolved: the reconciler distinguishes **pending-retrying** (owed, within retry budget — not yet an alert) from **exhausted** (retry budget spent, escalate). The deadline alerts on *exhaustion*, not on *first-miss*. *(Refined in §4.5.3; same pattern applies to egress emitted-vs-confirmed.)*

**QA-2 — Idempotency key collision across file re-sends. (TRACKED — investigate prior art)**
Ingress idempotency key = file id + projection id. But what is "file id"? If a client **resends a corrected version of the same file** (same name, same logical slot, different data), is that the same file id (→ deduped → the correction is silently dropped!) or a new one (→ both ingested → duplicate)? This is a genuine correctness fork and the doc doesn't define file identity.
*What's needed:* **First investigate how ETL solves this today** — it already ingests client files and must handle resends/corrections somehow; that prior art is the cheapest input. Then define inbound file identity — content hash (a corrected file is a new id; an accidental identical resend is deduped — probably correct) vs client-declared version vs delivery-slot. Determines whether corrections work and whether accidental resends double-ingest. **Recommend content-hash + client-declared-version composite, validated against ETL's current behavior.**

**QA-3 — Split validation is all-or-nothing vs per-projection, and the doc conflates them. (TRACKED)**
§4.5 says inbound validation can "accept good rows, dead-letter bad rows." But with a *split*, a single bad row may contribute columns to *multiple* projections (cols 1-5 order, 6-12 account). If row 400 is malformed in its account columns but valid in its order columns, does the order projection get row 400 and the account projection dead-letter it? Now the two domains have **different row populations from the same file** — a subtle consistency gap distinct from K1.
*What's needed:* define row-level validity semantics under split — is validity per-row-whole (a bad row is excluded from ALL its projections) or per-projection (a row can succeed in one projection and fail in another)? Per-row-whole is safer (keeps domains aligned) but rejects more. **Fill: decision needed; interacts with K1. Recommend per-row-whole by default, per-projection only by explicit opt-in.**

**QA-4 — Checkpoint resume + the hydration cache in Redis: TTL eviction during a long EoD outage. (RESOLVED in-doc)**
If a feed is killed and resumes after the Redis TTL expires, the cache is gone → graceful re-fetch (already designed). But if the feed is *paused mid-run for hours* (e.g., a domain outage) and the TTL is shorter than the outage, the cache evicts *during* the run, not just on resume. Resolved by restating the invariant: cache eviction is **always** safe (degrades to re-fetch) by design — there is no path where losing the cache is a correctness failure, only a performance one. The TTL must merely be tuned longer than the *common* pause, not the worst case. *(Already implied in §3.6; made explicit here.)*

**QA-5 — The sealed service identity is a single point of catastrophic data access. (TRACKED → links D5)**
If feeds run under a sealed service identity entitled to data, and that identity is compromised, the blast radius is **all client data the identity can reach** — potentially every client. The doc's data-blind operator model protects against *human* over-access but concentrates *machine* access in the service identity. This is the dark side of "no human in the path."
*What's needed:* D5 (sealed-identity scope) is now **security-critical, not just operational** — per-domain or per-sensitivity-tier identities limit blast radius; secret rotation, short-lived credentials, and per-run scoped tokens should be evaluated. **Fill: elevate D5 from "blast radius" deferred-refinement to a security design item; bring in security review. Recommend per-sensitivity-tier identities + short-lived scoped credentials per run.**

**QA-6 — Replay of a partially-delivered egress feed vs the audit record. (RESOLVED in-doc)**
If an egress feed delivered 45 of 47 artifacts then failed, and is replayed, the audit spine must not double-count or mis-state what RJ received. Resolved: artifact identity (run id + client + logical date + content hash) + plane idempotency means re-announcing the 45 delivered is a no-op, only the 2 missing deliver, and the audit log records *delivery events*, not *attempt events* — so the pane of glass shows 47 delivered once, not 92 attempts. *(Consistent with §3.7/§3.8; confirmed coherent under review.)*

**QA-7 — Poison inbound file can flood quarantine or block a source. (RESOLVED in-doc → risk register)**
A client sends a file that always fails validation (or a file that crashes a transform). Without bounds, it either retries forever (resource drain) or blocks the source's queue (head-of-line blocking). Resolved: per-source **bounded retry → dead-letter**, dead-letter is observable and does not block healthy feeds, and a repeatedly-failing source is rate-limited/circuit-broken, not retried unboundedly. Added to risk register ("poison-message / quarantine backlog"). The transform-crash case is contained by the §3.5 sandbox.

**QA-8 — Time-skew between split projections written at different times. (TRACKED → links K1)**
Under retry-to-convergence, the order projection lands at T1 and the account projection (after retries) at T1+40min. A reader querying between those times sees the order but not the account — the K1 dangling-reference case — *but also*, if either domain timestamps "ingested at," the two halves of **one logical file** now bear different ingest times, which may matter for point-in-time/audit queries ("what did we receive as-of T?"). The file was *received* atomically but *landed* non-atomically.
*What's needed:* decide whether domains should record the **file's receipt time** (atomic, from the outbox commit) rather than their individual **write time** (non-atomic), so a file's data shares one logical timestamp across domains. **Fill: part of the K1 firm-wide conversation — receipt-time vs write-time semantics for cross-domain ingest.**

**QA-9 — No stated behavior for a transform that is *deprecated/withdrawn* while feeds still reference it. (TRACKED)**
Transforms are immutable-versioned (good), but what happens when a transform version is found to be *defective* (produces wrong output) after feeds have used it? Immutability says don't mutate it — but feeds are actively calling it. Is there a "quarantine a transform version" mechanism that fails feeds closed rather than letting them keep producing known-bad output?
*What's needed:* a transform-version lifecycle state (active / deprecated / **revoked-defective**) and the feed behavior on each. Revoked-defective should fail the feed loud, not silently continue. **Fill: small addition to the registry/governance model; mirrors entitlement fail-closed.**

**QA-10 — The reconciler itself is a single point of failure for "did we notice." (TRACKED)**
Both egress (emitted-vs-confirmed) and ingress (all-N-projections) depend on a reconciler to surface incomplete states. If the reconciler is down or lagging, incomplete deliveries/ingests go unnoticed — the silent-failure case the whole audit story exists to prevent. *Who watches the reconciler?*
*What's needed:* the reconciler needs its own liveness/heartbeat monitoring and must itself be observable (last-run time, lag). This is the "who watches the overseer" problem (§3.5) applied to the reconciler. **Fill: reconciler liveness monitoring; small, but must be explicit or the safety net has an unmonitored hole.**

### C.3 Review summary

**Resolved in-doc (6):** ARCH-2, ARCH-3, ARCH-7, QA-1, QA-4, QA-6, QA-7 — mostly clarifications where the design was coherent but under-specified; the projection abstraction (ARCH-3) and the slow-vs-stuck reconciler distinction (QA-1) were the most substantive.

**Tracked — genuine holes needing a decision or a fact (11):**
- *One clarifying question each:* ARCH-1 (read vs write entity symmetry), ARCH-5 (15-min box placement), QA-2 (inbound file identity).
- *Small design additions:* ARCH-4 (ingress trigger model), ARCH-8 (template re-certification on domain drift), QA-3 (row-validity under split), QA-9 (defective-transform revocation), QA-10 (reconciler liveness).
- *Larger / cross-cutting:* ARCH-6 (transform-isolation mechanism — top open technical item, gated on the config-vs-compute ratio), QA-5 (sealed-identity blast radius — now security-critical, elevates D5), QA-8 (receipt-time vs write-time — folds into the K1 firm conversation).

**The two that most warrant attention before build:** **ARCH-6** (transform isolation — the only unresolved item on the EoD hot path, and it gates throughput) and **QA-5** (sealed-identity blast radius — the data-blind operator model inadvertently concentrates machine-level data access, which is a security finding, not an operational one). Neither is a flaw in the design's *shape*; both are depth the current fidelity hasn't reached.

**Overall:** the architecture survived the review intact — no finding required reversing a locked decision. The holes are under-specification (resolved) and genuine-but-bounded open items (tracked), consistent with the document's stated early-stage fidelity. The projection abstraction proved load-bearing under adversarial pressure: it absorbed the gather-vs-scatter objection (ARCH-3) and unified five concerns across both directions. The cross-domain consistency keystone (K1) is the highest-stakes item and is correctly refused for deferral.

---

*This document captures the design **in shape**. Figures, thresholds, and the routing default are pending the open items in Appendix A — most of which are facts to extract from the organization and contracts to co-design with adjacent teams, not unresolved design questions. Deferred refinements (Appendix B) are parked deliberately, to be resolved at higher fidelity.*
