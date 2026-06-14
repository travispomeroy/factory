---
status: accepted
---

# Seam swappability enforced by ArchUnit

CLAUDE.md makes it an invariant that all eight seams are interfaces with exactly
one v1 implementation and that **no code imports a concrete adapter class directly**
— the property that lets a second implementation (e.g. the Docker `Executor`,
[[0024-executor-contract-and-workspace-local-config]]) slot in without reshaping
callers. An invariant that lives only in prose erodes; nothing fails the build when
`phases/implement` reaches for `adapters.scm.gitlab.GitLabScmStub` directly.

## Decision

Enforce it with **ArchUnit** as a test in the normal `mvn test` run
(`SeamConformanceTest`). The headline M0 rule: *no class outside the wiring layer
may depend on a concrete adapter* — concrete adapters being classes in the
implementation subpackages (`..adapters.tracker.jira..`, `..adapters.scm.gitlab..`,
`..adapters.docs.confluence..`, `..adapters.knowledge.git..`, `..gates.channels..`,
`..executor.local..`, `..agent.claude..`), and the wiring layer being `..config..`
plus Spring `@Configuration` classes (the only code that legitimately names the v1
impl to bind it). Every seam interface and stub documents itself as governed by
this rule.

Each rule ships with **tripwire tests** proving it is not vacuous: one asserting
the guarded concrete adapters actually exist and are matched by the predicate
(else a misspelt package makes the rule a false green), and one feeding a negative
fixture (`architecture.fixture.ConcreteImportingClass`) that the rule must reject.
A conformance rule that cannot fail is worse than none.

## Consequences

- ArchUnit (`archunit-junit5`) is an M0 test dependency; the rule runs on every
  build (sub-second), not behind a profile.
- New seams/adapters extend the concrete-adapter predicate; a second production
  impl of a seam is a deliberate, ADR-worthy event, not an accident.
- This guards *swappability*, not behavior — the per-slice tests remain the
  behavioral ground truth. It is the one architectural invariant with no natural
  per-slice home.
