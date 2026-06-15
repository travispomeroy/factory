# Conduit — Scenario Playbook
### How real users move through Conduit, and why it beats today

**Audience:** Product leadership · storyboard-first.
**Purpose:** Walk the journeys a user actually takes, in enough detail to (a) judge whether Conduit earns its existence and (b) pressure-test the design. Each scenario ends with **Why it beats today** and an honest **Gaps surfaced** — because storyboarding is the best gap-finder we have, and a few of these walks exposed steps the architecture hadn't yet named.

### The recurring cast
- **Maya** — junior data-movement analyst. Builds and operates feeds. **Not** data-entitled — she never sees client data (the default operator).
- **Dev** — senior client-implementation specialist. Builds *and* is data-entitled; performs production sign-offs.
- **Sam** — flow-team engineer. Authors new transforms/templates/plugins when the library lacks one.
- **Priya** — core Conduit platform team. Owns the rails; not in the loop for everyday flows.
- **Clients:** *Raymond James (RJ)* on the outbound side; *Meridian Capital* on the inbound side.

### How to read a scenario
**The moment** (trigger) → **Today** (the pain across 3–4 tools) → **The Conduit journey** (what the user does, step by step) → **Behind the glass** (the machinery that makes it work) → **Why it beats today** → **Gaps surfaced**.

---

## Read this first: Conduit is not an ETL replacement

The reflex when a platform like this is proposed is to compress it: *"so it replaces ETL — how long will that take?"* That question is a category error, and acting on it would quietly destroy the thing.

- **ETL is one of four tools Conduit absorbs** (ETL, feeds, report-generator, and the connective tissue of the SFTP/API-Hub services). Scoping Conduit as "an ETL replacement" silently deletes three-quarters of its reason to exist.
- **Several scenarios below exist in *none* of today's tools** — the single pane of glass (Scenario 3), governed/explainable transforms (Scenario 5), entitlements where today there are *none* (every scenario), and cross-domain write consistency (Scenario 2). These aren't gold-plating; they are the capabilities that make a *platform* instead of a fourth silo.
- **The scenarios are the irreducible capability surface.** Each one removed to hit a date doesn't *descope* Conduit — it rebuilds one of the tools we're retiring. This is exactly how the first design attempt failed (a thin veneer over untouched tools). The playbook exists to make that visible *before* it happens.

**So when someone asks "how long to replace ETL?", the honest answer is "that's the wrong unit — here is the actual surface,"** and you hand them these scenarios.

### Scale *and* staircase — this is big, and it is eaten incrementally

The scenarios show the *destination*, and the destination is large — that is the point. But large does **not** mean a multi-year big-bang. Conduit is delivered by **strangulation**: today's tools are wrapped and replaced one box at a time, and **every scenario lands value on its own** without waiting for the others. The build order is **egress-custom → egress-standard → ingress** (riskiest-but-highest-leverage first as a dress rehearsal, most politically-loaded last), over read-path **Phase 0** (read the still-live monolith — zero new dependencies), **Phase 1** (fresh reads move to domain APIs), **Phase 2** (bulk flips to Snowflake when entitlements land). A single standard egress feed (Scenario 1) is shippable and valuable long before EoD-burst hardening (Scenario 6) is perfected. The firm has a **running, improving system at every step** — never a two-year dark period, never a lights-off cutover. *Read the staircase before the scale if you're worried about timeline: the size is real, and so is the incremental path through it.*

Each scenario below is tagged with the **phase** in which it first lands.

---

## Scenario 1 — Onboard a new *standard* report to a client *(Egress · standard box · 🪜 Phase: egress-standard / read Phase 0)*

> **The moment.** RJ has signed. They want the standard **Positions** report delivered to their SFTP endpoint, end-of-day, in their required column layout. Maya is asked to onboard it by Friday.


**Today.** Maya opens feeds, finds the transactions/positions base class buried in code, copies an existing client's job, edits client-specific bits she only half-understands, hard-codes RJ's quirks, and asks an engineer why the base class excludes certain rows. Nobody can later explain why RJ's file looks the way it does without reading the code. Setting up delivery means a separate tool and a ticket to whoever owns SFTP connections.

**The Conduit journey.**

```mermaid
journey
    title Maya onboards the Positions report for RJ
    section Compose
      Pick blessed "Positions" template: 5: Maya
      Template auto-includes positions+accounts+orders & joins: 5: Maya
      Set client = RJ (becomes entitlement filter): 5: Maya
    section Shape the output
      Map canonical fields to RJ's column layout: 4: Maya
      Pick named transforms (e.g. scale_decimal): 4: Maya
      Choose destination = RJ SFTP profile: 3: Maya
      Set failure policy = all-or-nothing: 4: Maya
    section Prove & ship
      Data-blind preview (masked values, real shape): 4: Maya
      Submit for production sign-off: 3: Maya
      Dev (entitled) validates & signs off: 5: Dev
      First EoD run → delivered → confirmed: 5: Maya
```

Step by step, with detail:

1. **Pick the blessed template.** Maya selects the org-wide **Positions** template. It is *opinionated*: it already knows it needs the `positions`, `accounts`, and `orders` logical entities and how they join. Maya does not assemble the query — she accepts the firm's blessed recipe. *(This is the "standard" experience: pick feed, pick destination, ship.)*
2. **Set the client.** Maya sets the client to RJ. **This is not a filter Maya writes — it's the entitlement selector.** The system will enforce that this feed can only ever contain RJ-entitled rows, below Maya's reach. Maya could not leak BNY's data into RJ's file even if she tried.
3. **Map to RJ's layout.** RJ wants columns named and ordered their way, dates as `MM/DD/YYYY`, amounts in dollars. Maya does this in the **column-mapping UI** — pure declarative mapping (rename, reorder, format). For the dollars conversion she *selects* the named `scale_decimal(factor: 100)` transform from the library. She writes no logic.
4. **Choose the destination.** Maya picks RJ's SFTP delivery profile. Conduit hands finished files to the **SFTP plane**; Maya doesn't touch connection details.
5. **Set the failure policy.** RJ wants complete files only — Maya sets **all-or-nothing**. (Had RJ wanted partial, she'd set complete-rows-only *with* completeness metadata — a recorded part of RJ's feed contract.)
6. **Prove it — data-blind.** Maya runs a preview. Because she isn't data-entitled, she sees the **shape** with masked values (`balance: ████`) and confirms the mapping and layout are right without seeing a single real RJ balance.
7. **Production sign-off.** Maya submits the feed. **Dev**, who *is* entitled for RJ, reviews the actual output and signs off. That sign-off is recorded immutably: *"Dev validated `positions-RJ` v1 for production on [date]."*
8. **First run.** At EoD the feed runs under a **sealed service identity** (not Maya, not Dev — so it survives either of them leaving), produces the file, lands it, announces it; the plane delivers and confirms. The audit pane shows: delivered, 12,400 rows, confirmed at 18:42.

**Behind the glass.** Blessed template → logical-entity binding → hydration engine (positions bulk-read, accounts/orders hydrated by FK) → declarative mapping + named transform → landing zone → announce → SFTP plane → confirmation event → audit spine. Every step tagged with one correlation id.

**Why it beats today.** *"Why does RJ's file look like that?"* is answered entirely from RJ's config: it selects the Positions template, the `raymond_james_layout` mapping, and `scale_decimal`. All named, all greppable, no code-reading. A junior built it safely without ever seeing regulated data. Delivery setup was a dropdown, not a ticket.

**Gaps surfaced.**
- **🆕 SG-1 — template bootstrapping.** This story assumes the **Positions** blessed template *already exists*. On day one the library is empty. The *first* client of any report type pays the cost of authoring **and certifying** the template — that onboarding looks like a *custom* build (Scenario 5), not this smooth standard path. **The "standard box is trivial" promise is true only after the library is seeded.** Worth setting product expectations: early onboardings are heavier; the curve flattens as the blessed library fills. *(New — added to design tracker.)*
- **🆕 SG-2 — destination prerequisite.** "Pick RJ's SFTP profile" assumes the SFTP profile/connection *exists*. For a brand-new client it may not — onboarding has an implicit prerequisite step (register the client's SFTP destination in the plane/registry) that is **not Conduit's** but **blocks the flow**. Sequencing to make explicit in the onboarding playbook.
- **Existing tracked:** sign-off inheritance from a blessed template (**D3** — does step 7 even need Dev if the template is already certified and only the *mapping* changed?); audit grade (**#6**).

---

## Scenario 2 — Existing client adds a new file to an *ingress* feed *(Ingress · 🪜 Phase: ingress — last box; lands after egress is proven)*

> **The moment.** Meridian Capital already sends us a daily holdings file. They now want to *also* send a daily **trades-and-accounts** file: the first 5 columns describe an order, the last 7 describe an account. Order data must land in the Orders domain; account data in the Accounts domain.

**Today.** Someone writes a new ETL job with a hand-coded parser, a switch statement that decides which columns go where, and direct writes to two services. If one write succeeds and the other fails, the data is half-loaded and nobody knows. The split logic lives in code.

**The Conduit journey.**

```mermaid
sequenceDiagram
    participant M as Meridian (client)
    participant LZ as Landing zone
    participant C as Conduit
    participant OD as Orders domain
    participant AD as Accounts domain
    participant R as Reconciler

    M->>LZ: drops trades-accounts file
    LZ-->>C: file-arrival trigger
    C->>C: recognize feed + validate inbound contract
    C->>C: split into projections (order cols / account cols)
    C->>C: record "file accepted, 2 writes owed" (outbox)
    par independent idempotent writes
        C->>OD: write Order projection (idempotency key)
        C->>AD: write Account projection (idempotency key)
    end
    OD-->>R: order confirmed
    AD-->>R: account confirmed
    R->>C: all owed writes confirmed → file fully ingested
```

Step by step:

1. **Define the inbound feed.** Maya creates a new ingress feed for Meridian's trades-accounts file. Because Meridian is already integrated, the *source connector* (their SFTP drop) already exists — she's adding a new **file type**, not a new client.
2. **Declare the inbound contract.** Maya describes the expected file shape (columns, types). This becomes the contract Conduit validates every arrival against.
3. **Declare the split.** Maya defines two **projections** declaratively: columns 1–5 → `Order` entity → Orders domain; columns 6–12 → `Account` entity → Accounts domain. No code — a declarative split spec.
4. **Map each projection.** For each projection, map the file's columns to the logical entity's shape, selecting named transforms where formats differ.
5. **Set validation & failure policy.** What happens to a malformed row? Maya sets the per-source policy (e.g. quarantine bad rows, alert).
6. **Prove it — data-blind**, sign-off, same as egress.
7. **A file arrives.** Meridian drops the file; Conduit picks it up, validates, splits, and writes both projections **independently and idempotently**. It first records "file accepted, 2 writes owed" so nothing can be lost. The **reconciler** confirms both landed; the audit pane shows the file fully ingested.

**Behind the glass.** File-arrival trigger → inbound-contract validation → declarative split into projections → transactional outbox ("2 writes owed") → idempotent per-projection writes to domains → ingest ledger → reconciler. The **projection** is the unit of split, map, write, and reconcile.

**Why it beats today.** The split is declarative and explainable, not a buried switch statement. And the half-loaded nightmare is designed out: if the Accounts write fails, it's a *durably owed* write that retries to success, and if it can't, the reconciler **surfaces an incomplete ingest** instead of leaving production in an unknown state.

**Gaps surfaced.**
- **🆕 SG-3 — inbound file *recognition/routing*.** When a file lands in the landing zone, **how does Conduit know which feed/inbound-contract it belongs to?** Meridian now sends *two* file types to *one* drop. Recognition by filename pattern? By a manifest? By content sniffing? If it guesses wrong, it validates against the wrong contract and quarantines a good file (or worse, mis-routes). This is distinct from file-*identity* (O-2, which is about resends/corrections). **New, and it's a real ingress design gap.** *(Added to tracker.)*
- **Existing tracked:** the **ingress trigger model** (ARCH-4 — does file-arrival eventing exist, or only scheduled polling?); **cross-domain consistency** (K1 — the half-loaded case, the keystone); **file identity** (O-2); **row validity under split** (O-3); **domain idempotent-write keys** (#7).

---

## Scenario 3 — "What did we actually send this client?" *(The single pane of glass · 🪜 Phase: foundational — event spine built first, beneath the first feed)*

> **The moment.** RJ calls, upset: *"We never received our positions file on March 3rd."* Or worse, a regulator asks the firm to prove exactly what RJ received in Q1.

**Today.** Dev opens five tools. Which one owns that delivery? Who owns the config? When did it run? Did it actually land? Hours of forensics across feeds, the SFTP tool, logs, and someone's memory — and the answer is still "we think so."

**The Conduit journey.**

1. Dev opens Conduit, searches **client = RJ, date = March 3**.
2. The pane shows every feed for RJ that day: the Positions feed ran at 18:30, produced a 12,400-row artifact, landed at 18:31, the plane delivered at 18:42, **confirmed received**. It shows which template, which mapping, and which transform *versions* applied.
3. Dev sees the delivery *was* confirmed — and can show RJ the confirmation timestamp. Dispute closed in minutes.
4. For the regulator, Dev (data-entitled) can drill into the *contents* of exactly what was sent; Maya, were she looking, would see the delivery *happened* but not its contents.

**Behind the glass.** Every lifecycle event (produced, landed, announced, delivered, confirmed) carries one correlation id and is appended to the event spine, projected into a queryable, retained store. The pane is a query over that projection. Delivery confirmation comes from the **plane** echoing the correlation id.

**Why it beats today.** This is *the* reason Conduit exists, stated as a user moment: five tools and a forensic afternoon collapse into one search. It is also the audit/compliance backbone — provable history of what every client received, when.

**Gaps surfaced.**
- **Existing tracked:** **scenario-1 grade (#6, 🟨 PRODUCT)** — is this an ops convenience or a regulatory audit record? It changes retention, immutability, and how far back Dev can search. *This scenario is the clearest reason that question is product's to answer.* Also: the pane's value is **100% dependent on the plane emitting confirmation events with our correlation id** (a co-design contract). Without it, step 3 can't say "confirmed."
- **🆕 SG-6 — audit retention window.** "Prove what RJ received in Q1" implies a retention horizon. How far back must the pane answer — 1 year? 7? Drives storage and is downstream of the audit-grade decision. *(Folds into #6.)*

---

## Scenario 4 — A client changes their file format without telling us *(Ingress drift · fail-loud · 🪜 Phase: ingress — with the ingress box)*

> **The moment.** Meridian's IT team adds a column to their trades file and reorders two others. They don't tell anyone.

**Today.** The hand-coded parser reads by position, silently grabs the wrong columns, and ships **account data into the Orders domain**. Nobody notices until downstream data is corrupted and someone spends a week tracing it.

**The Conduit journey.**

1. Meridian's altered file lands.
2. Conduit validates it against the **inbound contract** and detects the mismatch — columns don't match the expected shape.
3. It **quarantines** the file and **alerts** the flow team. *It does not guess. It does not mis-map.* No corrupt data enters any domain.
4. Maya reviews a **diff**: "expected 12 columns, got 13; column 6 changed." She forks the inbound contract, re-maps, re-validates, and (on a structural change) it re-enters sign-off.
5. She **reprocesses** the quarantined file against the corrected contract. It ingests cleanly.

**Why it beats today.** The difference between *"silently corrupted the Orders domain"* and *"quarantined and alerted, zero bad data, fixed in an hour"* is the difference between a week-long incident and a non-event. **Fail-loud on drift is the single most valuable ingress property** because the source is uncontrolled and the failure mode is silent corruption *into* the firm.

**Gaps surfaced.**
- **🆕 SG-4 — ingress reprocessing/replay.** Step 5 ("reprocess the quarantined file") is a flow we designed for *egress* (checkpoint/replay) but **never explicitly for ingress**. Reprocessing a corrected inbound file needs: the quarantined original retained, a re-run against the new contract, and idempotency so a partially-ingested earlier attempt isn't double-applied. **New — ingress replay deserves explicit design.** *(Added to tracker.)*
- **Existing tracked:** there's **no OAS for a client's CSV** — the inbound contract is Conduit-defined and must be versioned by us; how it's captured/versioned is part of the ingress template model.

---

## Scenario 5 — A client needs a calculation nobody's built yet *(Transform governance · the no-more-if-else story · 🪜 Phase: egress-custom — the first box; governance is core from day one)*

> **The moment.** RJ negotiates a carve-out: a derived "adjusted cost basis" field computed from three other fields by a rule unique to their contract. The library has no transform for it. The feed is due Monday.

**Today.** An engineer adds `if (client == RJ) { ...special logic... }` to the egress code. It works. It's invisible. Six months later nobody remembers why RJ's cost basis differs, and the if-statement has spawned cousins for ten other clients.

**The Conduit journey.**

```mermaid
flowchart LR
    A[Maya hits a wall:<br/>no transform for adjusted cost basis] --> B[Sam authors<br/>adjusted_cost_basis transform<br/>pure · typed · unit-tested]
    B --> C{Central review board<br/>certifies}
    C -->|approved| D[Transform enters library]
    D --> E[Maya selects it by name<br/>in RJ's feed config]
    D --> F[Now a dropdown for<br/>every other flow team]
```

1. Maya's mapping can't express the rule — it's *computation*, not mapping. She flags it.
2. **Sam** (flow-team engineer) authors a named transform: `adjusted_cost_basis(...)` — a pure, typed, unit-tested function. It contains **no client name** and branches on no client identity; RJ-ness lives only in RJ's config *selecting* it.
3. The **central review board** certifies it (it touches client financial data — tiered review).
4. Maya selects `adjusted_cost_basis` by name in RJ's config. *"Why does RJ's cost basis differ?"* → RJ's config selects that named, versioned, tested transform. Explainable forever.
5. The transform is now in the library — a **dropdown for every future flow team**. The next client who needs it writes zero code.

**Why it beats today.** The if-else swamp is replaced by a governed, named, reusable, explainable capability. Authorship is open (any flow-team engineer); admission is governed (the board). The firm's transform library *appreciates* — each new client's hard part becomes the next client's dropdown.

**Gaps surfaced.**
- **🆕 SG-5 — certification SLA / expedited path.** "Due Monday" collides with "review board certifies." **If certification is slow, the board becomes the new bottleneck** — the exact "go ask the one team" problem Conduit exists to kill, relocated. Is there an expedited/tiered path for time-sensitive client deadlines (e.g. provisional certification for a low-blast-radius transform, full review to follow)? **New — a real tension between governance and client deadlines that product and the core team must resolve.** *(Added to tracker.)*
- **Connects to:** the **config-vs-computation ratio (#5)** — if most onboardings need a *new* transform (Sam) rather than *composition* (Maya), the board's throughput is the gating constraint on the whole firm's velocity. This scenario is *why* that ratio matters.

---

## Scenario 6 — End-of-day burst, with a mid-run failure *(Scale · checkpoint · replay · observability · 🪜 Phase: hardening — matures across all phases; not a prerequisite for the first feeds)*

> **The moment.** It's 6:00 PM. Hundreds of feeds fire for EoD external reporting. Partway through, the Accounts domain has a hiccup and one large feed's hydration dies at row 400,000 of 1,000,000.

**Today.** In ETL, a single bad pipeline once took the whole tool down for **20 hours**. A mid-run failure means replay from step zero — re-pull everything — and if it straddles the reporting deadline, every client's report is late.

**The Conduit journey.**

1. At 6:00 PM, feeds fire. Each produces artifacts into the **landing zone**, which buffers the burst — Conduit generates as fast as it can while the plane drains at the pace endpoints tolerate.
2. The big feed's hydration dies at 400k. Because it **checkpointed each batch** (cursor + the accounts already fetched), it does **not** restart. A stateless worker picks it up and **resumes from row 400,001** — without re-fetching the 400k accounts it already pulled.
3. One bad feed is **sandboxed** — it cannot take down the engine or any other feed. (No 20-hour outage.)
4. The **reconciler** watches: by the deadline, are all announced artifacts confirmed delivered? It flags the two feeds still draining and pages the on-call — *visible*, not silent.
5. By 6:50 PM all feeds are delivered and confirmed; the pane shows green.

**Why it beats today.** Bounded blast radius (sandbox), resume-not-restart (checkpoint), burst absorption (landing-zone buffer), and *visible* completion (reconciler) turn a potential 20-hour outage into a 50-minute self-healing run.

**Gaps surfaced.**
- **🆕 SG-7 — feed prioritization / QoS under contention.** When hundreds of feeds fire at once and capacity (workers, domain-API rate limits) is finite, **what runs first?** A regulatory filing due at 7 PM must not queue behind a nice-to-have internal report. The design has no prioritization/QoS model. **New — needed for EoD contention.** *(Added to tracker.)*
- **Existing tracked:** the **replica-backing risk (A.4)** — if a domain's bulk endpoint is secretly operational-store-backed, this burst is what takes it down at close; the **EoD load model (#4)** — we still owe the back-of-envelope that proves the burst is survivable.

---

## Scenario 7 *(bonus)* — Moving an existing feed off ETL onto Conduit *(Transition · 🪜 Phase: ongoing — the strangulation mechanism itself, runs throughout)*

> **The moment.** The firm decides to migrate RJ's existing ETL positions feed to Conduit.

**The journey, briefly.** Rebuild RJ's feed in Conduit (often: pick the blessed template + mapping, per Scenario 1). Run **both** ETL and Conduit in parallel. A **semantic-parity** harness compares outputs on *meaning* (right amounts, right rows), not bytes (ordering/formatting differ harmlessly). Across at least one full business cycle — to catch quarter-end behavior — the named sign-off authority confirms parity, then cuts over. ETL's feed is frozen; Conduit's is live.

**Why it matters to product.** Migration is *gradual and safe* — no big-bang, no "lights off." Clients see no disruption. The story to tell stakeholders: *"we replace feed by feed, proving each one matches before cutover; nothing goes dark."*

**Gaps surfaced.**
- **Existing tracked:** what happens when Conduit and ETL **disagree and Conduit is right** (ETL had a latent bug RJ depends on) — the bug-compatibility decision (fix the client vs replicate the bug as a *named* transform). Already in the migration-governance section.

---

## Appendix — New gaps this playbook surfaced (synced to the design doc)

Storyboarding pressure-tested the design and exposed **five new gaps** plus refinements to known ones. None reverse a design decision; all are bounded.

| ID | Gap | Scenario | Owner | Note |
|---|---|---|---|---|
| **SG-1** | Template bootstrapping — blessed library starts empty; first client of a report type bears author+certify cost | 1 | 🟦🟨 BOTH | "Standard box is trivial" is true only *after* the library seeds. Set product expectations on the early curve. |
| **SG-2** | Destination prerequisite — new client's SFTP profile must exist before the feed can ship | 1 | 🟦 TECH | Implicit onboarding step (plane/registry), not Conduit's but blocks the flow. Sequence it. |
| **SG-3** | Inbound file recognition/routing — which feed/contract does an arriving file belong to? | 2 | 🟦 TECH | Distinct from file-identity (O-2). Filename pattern / manifest / content-sniff — needs a model. |
| **SG-4** | Ingress reprocessing/replay — reprocess a quarantined/corrected inbound file safely | 4 | 🟦 TECH | Egress replay designed; ingress replay was not. Needs retained original + idempotent re-run. |
| **SG-5** | Certification SLA / expedited path — board must not become the new bottleneck on client deadlines | 5 | 🟦🟨 BOTH | Governance-vs-deadline tension. Consider provisional/tiered certification. |
| **SG-7** | Feed prioritization / QoS under EoD contention — what runs first when capacity is finite | 6 | 🟦🟨 BOTH | Regulatory feed must not queue behind a nice-to-have. No prioritization model yet. |

*(SG-6 / audit retention folds into open item #6, the audit-grade decision.)*

---

## Appendix — "Where's my tool?" — a crosswalk for the transition

**Why this appendix exists.** When the first design was road-shown, the first question from nearly everyone was *"I can't see the tool in this design."* That question is natural: the organization has been *shaped around* the tools — the ETL team, the feeds team, the SFTP team — so "tool" is the unit people think in. This crosswalk helps you locate a familiar capability while the picture is still tool-shaped in your head.

**But read it as a bridge, not a map of the destination.** Notice what the table actually shows: a single tool's capabilities don't land in "that tool's box in Conduit" — they **scatter across several capability-shaped scenarios, and different tools land in some of the *same* scenarios.** That scattering *is* the point. Conduit isn't organized as "ETL's replacement" + "feeds' replacement" + "report-gen's replacement"; it's organized around **capabilities**, and each of today's tools did a slice of several of them. So: read this once to find your footing, then read the scenarios on their own terms. The future isn't a new set of tools — it's a set of capabilities that several of today's tools each did part of.

### The crosswalk

| Today's tool | What it does today | Where that capability lives in Conduit | What Conduit *adds* that the tool never had |
|---|---|---|---|
| **ETL** (inbound: standard + custom) | Ingests client files, maps/transforms to canonical, routes into the firm; client-specific logic in code | **Scenarios 2** (new ingress file + split-to-domains), **4** (file-format drift, fail-loud), **5** (client-specific logic → governed named transforms). Design **§4.5** (ingress surface), **§4.5.2** (projection/split), **§4.5.3 / K1** (cross-domain consistency) | Governed, *explainable* transforms instead of opaque code; entitlements where there were none; fail-loud validation instead of silent mis-map; single pane of glass; cross-domain write consistency |
| **feeds** (outbound: standard) | Builds client reports from canonical data via SQL base classes; cross-domain hydration | **Scenarios 1** (onboard a standard report), **3** (single pane of glass), **5** (custom calculations). Design **§4** (egress surface), **§3.2–3.3** (logical entities + hydration engine), **§6 / §11.6** (Snowflake vs API read paths) | Author in business terms (logical entities) instead of SQL against the DB; reusable blessed templates; entitlements; auditable record of every delivery; a real answer to the cross-domain hydration problem |
| **report-generator** (outbound: custom) | Arbitrary user SQL → CSV — the "escape hatch" | **Scenario 5** (the custom path, now via composition + governed transforms, not arbitrary SQL), **Scenario 1** (the standard path it never had). Design **§4** (custom as governed composition, not a backdoor), **§4.1** (transform governance) | The custom capability *without* the opacity — composition of named, certified, tested parts instead of arbitrary SQL nobody can later explain; entitlements; the audit trail |
| **SFTP plane / API Hub** (delivery services) | Moves finished artifacts to clients; connection management | **Scenarios 1, 2, 3** (the produce → land → announce → deliver → confirm path runs through them). Design **§3.6–3.7** (delivery handoff, planes), **§14** (a tool can plug into Conduit's delivery layer) | Conduit *consumes* these as platform services rather than rebuilding them — and adds delivery confirmation echoed into the single pane of glass; in the mature state (**§14**) other tools can use this delivery layer too |
| **Branded reporting** *(capability the firm wants, no tool today)* | — (today: flat CSV only) | **Design §13** (presentation layer — BI dashboards or rendered PDFs at the edge) | Pixel-perfect branded reports and dashboards, attached at the edge with no core change, entitlement enforced before rendering |

### How to use this in a roadshow

- **Lead with the scenarios, not this table.** Walk people through two or three capability scenarios first, so they *feel* the capability-shaped framing. Keep this crosswalk in your back pocket.
- **When someone asks "where's my tool?"** — *then* turn here. Ask which tool, point to the scenarios and design sections that carry its capabilities, and draw attention to the **last column**: the capability survives *and* gains things the tool never had.
- **Let the scattering do the talking.** The fact that ETL's capabilities span scenarios 2/4/5 and feeds' span 1/3/5 — overlapping at 5 — is the most honest way to show that Conduit is organized around capabilities, not tools. You don't have to argue the thesis; the table demonstrates it.

> *This crosswalk is a transitional aid. Its job is to get someone from "I can't see my tool" to "I can see where my capability lives — and what it gains." Once that lands, the tool-shaped lens can be set down; the scenarios and the four-box model are how Conduit is actually organized.*

---

*This playbook is illustrative, at storyboard fidelity. The journeys are real paths through the current design; the gaps are genuine and tracked. Use it to judge whether the user moments justify Conduit — and to decide which gaps to close first.*
