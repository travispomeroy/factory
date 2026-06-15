# Conduit — Product Vision Brief
### One platform for moving data into and out of the firm

---

## Executive summary

**Conduit is a single, config-driven platform for all data movement — data flowing into the firm's domains, and data flowing out to clients.** Every flow is *described*, not coded: what a flow does, and why a client's output looks the way it does, is always answerable from its configuration. Users work in **business terms** — "send positions to this client," "land this file's order data in the Orders domain" — while Conduit resolves where data physically lives, how it's moved, and how it's governed underneath.

The platform is organized around **one model for every kind of data movement** — the four-box model — so a single team skill set operates all of it. Its capabilities:

- **Config-driven, fully transparent.** Flows are declarative. No "go read the code" — the *why* lives in greppable configuration, not buried logic.
- **Business-term authoring.** Users compose flows from **logical entities** (positions, accounts, orders), not physical systems. The source and destination are resolved by the platform.
- **Reusable, governed building blocks.** Named, certified transforms and blessed flow templates are built once and reused everywhere, so capability *compounds* — each new client's hard part becomes the next client's dropdown.
- **A single pane of glass.** One place answers "what did this client receive, when, and why" — an auditable, end-to-end record across every flow.
- **Safe with regulated data.** Row-level entitlements are enforced by the platform; people can build and operate flows for data they're never permitted to *see*; production changes carry an immutable human sign-off.
- **Resilient at scale.** Flows checkpoint and resume rather than restart; the platform absorbs end-of-day bursts and scales elastically; failures are contained and self-healing, never silent.
- **Self-service and testable.** Non-technical authors build and **dry-run** flows themselves; correctness is verified by automation rather than by hand, flow after flow.

---

## The four-box model

The model: **two directions × two authoring styles.** The direction is *which way data moves*; the style is *who composes the flow.* Both styles produce the same kind of governed, declarative flow and run on the same engine — which is what lets one team operate all four boxes.

|              | **Standard** *(platform-defined, pick & go)*                                  | **Custom** *(user-composed)*                                                  |
|--------------|--------------------------------------------------------------------------------|-------------------------------------------------------------------------------|
| **Ingress**  | Data arrives **already in our logical shape** → validate → split → route to the right domains | **External shape → our logical shape** (mapping + named transforms) → validate → split → route |
| **Egress**   | Pick a **blessed feed** (it knows its entities & joins) → choose destination → deliver | **Compose** the feed (entities + joins + transforms) → map to the client's layout → deliver |

*Standard and custom are not separate tools — they are one surface with a default. "Standard" means accept the blessed, opinionated flow as-is; "custom" means open it up and compose. A user can start standard and drift into custom in the same place.*

---

## The data-movement spine (the four boxes, as flows)

Data moves left-to-right: **external sources → into the firm's domains → out to clients.** Ingress is the left half, egress the right half; standard/custom is *how each flow is authored* within its half.

```mermaid
flowchart LR
    subgraph SRC["External Sources"]
        direction TB
        F[Files]
        A[Source APIs]
        SS[Snowflake Share]
    end

    subgraph INGRESS["⬅ INGRESS — into the firm"]
        direction TB
        IC["CUSTOM: external shape<br/>→ our logical shape"]
        IS["STANDARD: already<br/>in our logical shape"]
        IVR["validate · split · route to domains"]
    end

    subgraph CORE["The firm's Logical Entities"]
        direction TB
        D[(Domains:<br/>positions · accounts<br/>orders · users ...)]
    end

    subgraph EGRESS["EGRESS — out to clients ➡"]
        direction TB
        ESauth["STANDARD: pick a<br/>blessed feed + destination"]
        ECauth["CUSTOM: compose entities<br/>+ joins + transforms"]
        EMD["map to client layout · deliver"]
    end

    subgraph DEST["External Destinations"]
        direction TB
        SFTP[Client SFTP]
        CAPI[Client APIs]
    end

    SRC --> INGRESS
    IC --> IVR
    IS --> IVR
    IVR --> CORE
    CORE --> ESauth
    CORE --> ECauth
    ESauth --> EMD
    ECauth --> EMD
    EMD --> DEST

    style INGRESS fill:#e8f0fe
    style EGRESS fill:#e8f5e9
    style CORE fill:#fff8e1
```

**How to read it against the four boxes:**
- **Ingress / Standard** → top-left of the spine: a file already in our shape flows straight to validate-split-route.
- **Ingress / Custom** → an external shape is transformed to our logical shape first, then the same validate-split-route.
- **Egress / Standard** → a *blessed feed* is picked (it already knows its entities and joins); the user just chooses where it lands.
- **Egress / Custom** → the user *composes* the feed from logical entities, joins, and transforms, then maps it to the client's layout.

Whichever box, the data passes through the **same logical-entity core**, is governed the **same way**, and is observed through the **same single pane of glass.** The four boxes differ only in *direction* and *who authors* — the engine beneath them is one.

---

## What stays constant across all four boxes

The reason one model can cover everything: the capabilities below are *not* per-box features — they are platform-wide, applied identically to every flow regardless of which box it sits in.

| Capability | Applies to every box |
|---|---|
| **Logical-entity model** | Author in business terms; physical source/destination resolved underneath |
| **Config-driven transparency** | Every flow's behavior is declared, greppable, explainable |
| **Governed building blocks** | Named transforms + blessed templates, certified once, reused everywhere |
| **Row-level entitlements** | Enforced by the platform; build-without-see for regulated data |
| **Single pane of glass** | One auditable record of what moved, when, and why |
| **Checkpoint / replay / burst tolerance** | Resilient and elastic by default |
| **Self-service authoring + dry-run** | Non-technical authors build and test their own flows |

---

## Where this matures: Conduit as a platform

The capabilities above describe Conduit as a *system that moves data*. The larger arc is what it becomes once it's established: **a platform other systems plug into, rather than a tool that replaces them.**

The distinction is the difference between *"Conduit does the work"* and *"Conduit is the **spine** — orchestration, governance, observability, and delivery — and the work can be done by Conduit or by any system that conforms to its contracts."* A team that already has its own tool doesn't have to rebuild on Conduit; it can plug into the parts it wants:

- **Emit Conduit's events** → its activity appears in the same single pane of glass, so "what did this client receive, when, and why" answers across both Conduit-native flows *and* the foreign tool's.
- **Use Conduit's orchestration** → build and govern jobs in Conduit while delegating execution to its own system.
- **Use Conduit's delivery, notification, or presentation layers** → without changing how it assembles data.

```mermaid
flowchart LR
    subgraph TOOL["Conduit today — a tool"]
        direction TB
        T[Conduit does<br/>the work]
    end
    subgraph PLATFORM["Conduit matured — a platform spine"]
        direction TB
        SPINE["Conduit spine:<br/>orchestration · governance<br/>observability · delivery"]
        N[Conduit-native<br/>flows]
        FT[Foreign tools<br/>conforming to contracts]
        SPINE --- N
        SPINE --- FT
    end
    TOOL ==>|matures into| PLATFORM
    style TOOL fill:#eee
    style PLATFORM fill:#e8f5e9
```

This is both a capability milestone and a strategic one. Integration is offered in **tiers, each with an explicit, recorded guarantee level** — from "visible but not guaranteed" (a tool that simply emits events), to "fully guaranteed" (a tool certified to the same bar as a native component). Two lines never bend: a foreign tool's work is never allowed to become opaque without being labeled as such, and any tool touching regulated data must honor the **same** entitlement model — enforced and auditable — or it does not touch regulated data.

The strategic payoff: instead of *"Conduit replaces your tool"* (which is resisted), the platform offer is *"keep your tool, plug into Conduit, and gain the single pane of glass and governance for free"* (which is adopted). **Conduit's end state is not the last tool standing — it is the spine every data-movement system in the firm runs on, native or not.**

---

*This is a product vision at design stage. The capabilities describe Conduit's intended surface; the four-box model and data flows are the shape the design takes. Companion documents (full design record, scenario playbook) carry the depth behind each capability — including the platform-integration tiers summarized above (design record §14).*
