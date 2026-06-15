# Design Field Guide — Techniques, Gotchas & Review Questions
### Transferable instincts distilled from the Conduit design session

This is not about Conduit. It's the reusable layer underneath it — the moves that worked, the traps that recurred, and the meta-lessons — written so you can re-read it, share it with teammates designing their own systems, and use it in weekly design reviews. Each entry is grounded in the concrete moment it appeared, so it stays earned rather than abstract.

**The one idea under all of it:** *opacity is the enemy, at every scale.* Code you must read to understand, config that hides logic, an org date nobody owns, a platform dependency nobody can see into — they're the same disease wearing different clothes. Most of what follows is either *a way to eliminate opacity* or *a trap that quietly reintroduces it.*

---

## Part 1 — Design Techniques (the moves that worked)

**1. Define the load-bearing word first.**
Before designing anything, pin the term the whole design rests on. Ambiguity in a core term doesn't stay contained — it collapses the design later.
*Showed up:* the first move was forcing a precise definition of "custom," because it was on a collision course with "no hardcoding." Everything downstream depended on which definition won.

**2. Name the enemy, not its costume.**
The thing you're fighting is usually not the thing you first named. Find the real failure mode; the sharper principle is more useful than the vaguer one.
*Showed up:* "no hardcoding" → the real enemy was **opacity** (client logic you can only understand by reading source). SQL and config were never the problem. The reframe sharpened every later decision.

**3. Decompose the conditional.**
The single most reusable technique here: take an `if (condition) { logic }` and split it — **the condition becomes declarative config; the body becomes a named, versioned, tested unit referenced by name.** They get divorced. Now the *selection* is greppable data and the *computation* is testable in isolation.
*Showed up:* `if (client == RJ) dollarsToCents()` → RJ's config *selects* `scale_decimal(factor: 100)`. This pattern recurred for transforms, entitlements, splits, and joins.

**4. Facts are config; computation is a named unit.**
Declarative facts (names, formats, routes, mappings) go in config. Anything with an `if`, a loop, or a calculation goes in a named, pure, tested unit selected by name — **never inline.** The moment config can hold logic, it becomes an untested programming language with no debugger.
*Showed up:* the mapping-vs-computation line that governed the whole transform-governance model and the "trivially build a feed" UX.

**5. One contract, purpose-fit implementations.**
When two things are genuinely different but serve the same role, don't pick one — put a **uniform contract** over both and let the choice be a config value. You get the right tool per case *and* a single operating model.
*Showed up:* Snowflake (bulk) vs domain APIs (fresh) behind one connector contract; the source became a config value, and the "which engine" war became a routing rule.

**6. When the same primitive falls out of two separate problems, it's load-bearing.**
If a building block emerges independently from problems you derived separately, that's strong evidence it's correct and central — not a coincidence.
*Showed up:* the *named transform* appeared independently for custom-ingress and for egress client-logic; the *projection* abstraction unified ingress-split and egress-join. Both proved foundational.

**7. Substrate vs differentiator (buy the wheel, build the car).**
Split the system into *commodity* (someone sells it; building it is reinventing the wheel) and *differentiating* (only you can build it because it encodes your domain). Buy/reuse the first; spend your scarce effort on the second.
*Showed up:* the buy-vs-build analysis — connectors/runtime/scheduling are commodity (CloverDX/NiFi); the logical model, entitlements, and consistency are differentiators no vendor will ever have.

**8. Shape, not availability, picks the tool.**
"We already own it" and "it's powerful" are never reasons to use a tool. The *shape of the workload* is the only reason. Owning a license lowers cost, not shape-fit.
*Showed up:* Flink and Decodable were set aside despite a Confluent license, because the workload is bounded batch, not streaming. Right tool, wrong problem.

**9. Greenfield design, strangulation delivery.**
Design the *target* as if nothing existed (so you don't contort around legacy), but *deliver* by wrapping today's systems as components and replacing them incrementally. The clean design is the **destination**; the legacy-aware plan is the **route**. They're not rivals.
*Showed up:* rejected both the veneer-over-untouched-tools (v1) and the two-year big-bang; landed on wrap-and-strangle, box by box.

**10. Validate the abstraction cheaply, early.**
Find the lowest-cost way to prove your central abstraction holds before betting on it. If a later migration is "just a config change," the abstraction was right; if it forces a rewrite, you found out cheap.
*Showed up:* Phase 0 (read the still-live monolith behind the connector contract) doubled as the validation harness — if monolith→Snowflake is one config line later, the contract held.

**11. Give a model, not a number.**
When asked "how many / how much" before you have the inputs, deliver the *formula and its variables*, not a fabricated figure. A capacity number with no load model behind it is theater — and experts know it.
*Showed up:* the capacity section gave `peak workers ≈ work / (throughput × window)`, capped by the downstream ceiling, with each variable tagged to the open fact it needs.

**12. Steelman before you decide.**
Argue the other side's *best* case — out loud, in the doc — before choosing. It either changes your mind or makes your decision bulletproof.
*Showed up:* repeatedly steelmanned GraphQL federation, the head-of-architecture's Snowflake objections, and the buy option, before recommending against (or partially for) each.

**13. Storyboard to find the gaps.**
Walking a full user journey end-to-end exposes the steps a component diagram hides. Scenarios are the best gap-finder you have.
*Showed up:* writing the scenario playbook surfaced five genuinely new gaps (template bootstrapping, file recognition, ingress replay, certification SLA, burst prioritization) that the architecture diagrams had missed.

**14. Review your own design adversarially.**
Put on the hostile-reviewer hats *before* the review meeting — architect (structure) and QA (failure modes). The findings become a pre-loaded backlog instead of an ambush.
*Showed up:* the two-persona pass produced 17 findings; none reversed a decision, but several (sealed-identity blast radius, transform isolation) became tracked work.

---

## Part 2 — Classic Gotchas (the traps that recurred)

**G1. The escape hatch eats the system.**
The moment you allow one ungoverned "just write code/SQL here" path, every genuinely hard case flows through it, ungoverned, and your clean model becomes a thin shell around the same old mess.
*Showed up:* report-gen's arbitrary SQL; the "5%" that can't be expressed declaratively; the plugin-as-swamp risk. Each had to be routed through governance, not left as a backdoor.

**G2. Two workloads, one mechanism (the false-simplicity merge).**
The urge to solve two genuinely different problems with one mechanism *because one feels simpler.* It isn't simpler — it's one mechanism doing one job well and the other badly.
*Showed up:* bulk-vs-fresh reads; throughput-vs-latency; 15-min-vs-EoD. Repeatedly the answer was two purpose-fit things behind one contract, not one thing straining to do both.

**G3. The demo's convenient assumption becomes a permanent constraint.**
A working prototype earns trust, and that trust silently transfers to its *shortcuts* — which were never tested because the prototype's scope never stressed them.
*Showed up:* the prototype's three hardcoded sources and in-memory join; "it works in the demo" on 1,000 rows says nothing about 50M. Contracts had to be written *first*, with the prototype conforming to them.

**G4. Same word, opposite mechanics.**
Shared vocabulary hides incompatible mechanisms. "Checkpointing," "join," "it's basically SQL" — the word matches; the behavior is the opposite.
*Showed up:* Kestra's checkpointing ≠ feed checkpointing; Flink's ≠ yours; "GraphQL is just distributed SQL" hid that one drags data over the network every run and the other doesn't. Always ask *what does this word mean mechanically here.*

**G5. Mutable state wearing config's clothes.**
Runtime state (cursors, caches, watermarks) is not configuration. Let them blur and you poison your "everything is declarative config" goal.
*Showed up:* checkpoints are per-run mutable state, kept out of the declarative config and given their own store and lifecycle.

**G6. Who watches the reconciler? (the unassigned silent-failure detector.)**
The most dangerous failures are invisible ones. Every "X should match Y" needs an owner who notices when it doesn't — *and that owner needs its own liveness check.*
*Showed up:* emitted-vs-confirmed delivery; the half-loaded cross-domain write; "who watches the overseer." Each silent gap had to be assigned to a reconciler, and the reconciler itself had to be monitored.

**G7. Don't assume symmetry — the trust boundary inverts.**
Mirror-image processes are not mirror images of *trust*. What you produce, you trust; what arrives from outside, you trust nothing.
*Showed up:* egress trusts its own artifact; ingress must validate-or-quarantine everything, because a silently mis-mapped inbound file corrupts a domain. The "reverse of egress" framing nearly hid this.

**G8. Resting on vapor.**
A correct design built on a dependency that is unbuilt, unowned, or "highly encouraged" is a latent failure. The architecture can be flawless and still fail because something it assumes isn't real yet.
*Showed up:* the unbuilt SFTP/API planes; the unowned entitlements date; the "encouraged but not enforced" read-replica backing. Each became a flagged dependency with prevent/detect/contain, not an assumption.

**G8a. "Encouraged" means "some won't" — and you can't see which.**
A safety property that's recommended-but-not-enforced *and* invisible at runtime will have non-compliant stragglers that only surface in an incident.
*Showed up:* replica-backed bulk reads — invisible to the caller, so a non-compliant domain melts under load with no warning. Needed a gate (prevent) + metadata (detect) + backpressure (contain).

**G9. Sunk cost in a technical costume.**
"We already built X" and org/ownership concerns are real *forces* but invalid *technical arguments.* Separate the engineering reason from the costume it's wearing, and route the politics to where it belongs.
*Showed up:* "feeds is our IP, why turn our back on it" and "reporting would move teams" were surfaced as org/political and removed from the technical tradeoff.

**G10. The category-error question ("just replace X, how long?").**
The reductive reframe that compresses a platform into a tool-swap. Answering it on its own terms guarantees you under-scope and rebuild the thing you were retiring.
*Showed up:* "just replace ETL, how long?" — answered with "that's the wrong unit, here's the actual capability surface," because ETL was one of four tools being absorbed.

**G11. The bottleneck just moved.**
"We removed the bottleneck" is often "we relocated it." Check where the constraint *actually* lives after your change.
*Showed up:* config-vs-computation ratio (did the work move from pipeline-author to transform-author?); the review board becoming the new "ask the one team"; the core platform team becoming a per-flow bottleneck. Each needed a guard so the bottleneck didn't just change job titles.

**G12. Fabricated precision.**
A specific number with no model behind it. It will be quoted later as if it were derived. Refuse to produce it; give the model instead (see Technique 11).

**G13. Overclaiming to the domain expert.**
An absolute claim on someone's home turf ("we'll never need manual testing") gets rejected on the first counterexample, and takes your credibility with it. Claim the defensible version.
*Showed up:* "fully automated, never manual" → reframed to "the manual burden stops *scaling with pipe count*; manual is reserved for exploratory + entitled validation." True, and it wins the expert instead of losing her.

**G14. Designing around people — and its opposite.**
Designing to avoid a political fight (a veneer over untouched tools) corrupts the architecture. But the over-correction — greenfield *in ignorance* of the landscape — over-builds flexibility nobody asked for. Design from *requirements*; mine the old systems for *what's needed*, discard *how they did it.*
*Showed up:* v1 (the veneer) was rejected for designing-around-people; the fix was greenfield-for-requirements-not-in-ignorance.

**G15. Blast-radius concentration.**
A control that protects against one failure mode can concentrate another. Always ask what the *new* worst case is.
*Showed up:* the sealed service identity protects against human over-access but concentrates *machine* access — compromise it and the blast radius is every client. The fix (per-tier identities, short-lived credentials) is a security item, not an operational one.

---

## Part 3 — Process & Meta Lessons

**M1. Distinguish shaping decisions from refinements — and keep fidelity even.**
Some decisions determine how the pieces fit (shape); others sharpen one piece (refinement). Don't polish one corner to a mirror finish while others are sketches — early design wants *even* coverage. Park refinements explicitly; don't rabbit-hole.
*Showed up:* the entitlement deep-dive got pulled back to body-altitude with refinements parked as deferred items, after it ran ahead of the rest.

**M2. Put a clock on it — beware analysis as comfort.**
Producing more design *feels* like progress and can be avoidance. Know when you've crossed from designing into avoiding. A third round of whiteboarding the same thing is the tell.

**M3. Decide deliberately — a shrug defaults to the costliest option.**
Refusing to make a buy-vs-build (or any) call doesn't avoid the decision; it defaults it — usually to the most expensive path (build everything) and the one your bias favors. Make it an *evidenced* decision with a cheap spike, not a default-by-inaction.
*Showed up:* last time the question was asked, the team shrugged and defaulted to build — which shipped a 50/50-received tool. The fix: gate the decision on a 2-week fit spike.

**M4. Separate facts-to-extract from decisions-to-make.**
Some "open questions" need a *fact from the org* (does the API support batch?); others need a *design call* (per-row vs per-projection validity). Different work, different owners. Don't treat a fact-gathering task as a design debate or vice versa.

**M5. Tag the owner (product / tech / both).**
Every open question has a natural owner. Product frames what the business needs; tech designs the mechanism; some need both. Tagging it routes the work and prevents "the tech team will figure out what the business wants."

**M6. The disease is fractal — apply the core principle at every scale.**
Your central principle usually applies recursively. Opacity in *code* (unreadable logic), in *config* (logic hidden in YAML), in the *org* (an unowned date), in the *platform* (a dependency you can't see into) — same disease, same cure (make it named, visible, owned).
*Showed up:* "opacity is the enemy" applied to code, to config, to the unowned entitlements date, and to uneven platform adoption — all the same shape.

**M7. Validate against the real harness, not the happy path you imagined.**
Test your design against the *actual* scenarios stakeholders give you, not the convenient path you had in mind while designing. The one scenario that breaks the model is the one worth finding early.
*Showed up:* the PO scenarios became the test harness; "slim domains return FKs not hydrated data" reshaped the entire engine from a join engine into a hydration engine.

**M8. Capture the *why*, or become the thing you're replacing.**
A design whose rationale lives in one person's head becomes the next opaque legacy system. The decision log (locked vs open, with reasons) is what lets the next person — and your future self — understand *why*, not just *what*.
*Showed up:* the running decision log was the antidote to "Conduit quietly becomes data-movement-tool #5 in eighteen months."

---

## Part 4 — The Design-Review Checklist

The gotchas, turned into questions to ask of *any* design (yours or a teammate's) in weekly review. If a design can't answer these, that's the conversation.

**Clarity & abstraction**
- [ ] What's the one word/term this design rests on, and is it precisely defined? *(T1)*
- [ ] What's the actual enemy here — and are we fighting it, or its costume? *(T2)*
- [ ] Where's logic vs declarative fact, and is the logic named/tested or inline? *(T3, T4)*
- [ ] Is there a unifying abstraction, or are we solving the same problem twice in different shapes? *(T6)*

**The traps**
- [ ] **Where's the escape hatch, and what will flow through it?** *(G1)*
- [ ] Are we merging two genuinely different workloads onto one mechanism for false simplicity? *(G2)*
- [ ] Which convenient assumptions from the prototype/demo are we about to make permanent? *(G3)*
- [ ] Any shared word hiding opposite mechanics? (does "X" mean the same thing everywhere?) *(G4)*
- [ ] Is runtime state leaking into config? *(G5)*
- [ ] Every "X should match Y" — who notices when it doesn't, and who watches *them*? *(G6)*
- [ ] At each trust boundary: what do we trust, and what must we validate/quarantine? *(G7)*
- [ ] What does this rest on that's unbuilt, unowned, or only "encouraged" — and can we even see it at runtime? *(G8, G8a)*
- [ ] Is any "technical" objection actually sunk cost or politics in disguise? *(G9)*
- [ ] Are we answering a category-error question on its own terms and under-scoping? *(G10)*
- [ ] Did we remove the bottleneck, or just move it? *(G11)*
- [ ] Any number in here without a model behind it? *(G12)*
- [ ] Are we overclaiming to someone whose domain this is? *(G13)*
- [ ] Are we designing around people, or from requirements? (and not over-building in ignorance) *(G14)*
- [ ] What new worst-case does each safety control concentrate? *(G15)*

**Decision hygiene**
- [ ] Shaping decision or refinement? (and are we polishing one corner while others are sketches?) *(M1)*
- [ ] Are we still designing, or avoiding? *(M2)*
- [ ] Are we deciding, or defaulting-by-shrug to the costliest option? *(M3)*
- [ ] Is each open item a fact to extract or a decision to make — and who owns it (product/tech/both)? *(M4, M5)*
- [ ] Does our core principle apply at a scale we haven't checked (config? org? platform)? *(M6)*
- [ ] Have we tested this against the *real* scenarios, or our imagined happy path? *(M7)*
- [ ] Is the *why* captured somewhere other than the designer's head? *(M8)*

**Build approach**
- [ ] What's commodity (buy/reuse) vs differentiating (build)? *(T7)*
- [ ] Is the tool chosen for workload shape, or because we have it / it's powerful? *(T8)*
- [ ] Is there a destination design *and* an incremental route to it? *(T9)*
- [ ] What's the cheapest way to validate the central abstraction before betting on it? *(T10)*

---

*Earned from one long design session, but none of it is specific to that system. Re-read before a hard design; bring the Part 4 checklist to reviews. The through-line, if you remember nothing else: **name things precisely, keep logic out of opaque places, put one contract over purpose-fit parts, decide deliberately, and capture the why.***
