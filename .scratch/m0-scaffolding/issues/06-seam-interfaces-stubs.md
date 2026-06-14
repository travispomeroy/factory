# 06 — Eight seam interfaces + Jira/GitLab stubs

Status: ready-for-agent
Type: AFK

## Parent

`.scratch/m0-scaffolding/PRD.md`

## What to build

Define all eight seam interfaces and ship stub implementations for the two v1
external integrations. Interfaces: `Tracker` (Jira), `Scm` (GitLab), `Docs`
(Confluence), `Channel` (terminal), `AgentRunner` (Claude Code), `Executor` (local
process), `KnowledgeStore` (git-native), `Environments` (config-declared).
`AgentRunner` returns token counts and run cost and accepts a model parameter per
role (ADR-0005); `Executor` is shaped `execute(workspaceDir, agentInvocation, env)
→ runResult` (ADR-0024). Ship stub `Tracker` and `Scm` that honor their interfaces
without calling live services. No code outside the wiring layer imports a concrete
adapter class.

## Acceptance criteria

- [ ] All eight interfaces are defined with method shapes consistent with the ADRs.
- [ ] `AgentRunner` exposes usage/cost and a per-role model parameter; `Executor` uses the `execute(workspaceDir, invocation, env)` contract.
- [ ] Stub `Tracker` and `Scm` implement their interfaces with no network calls.
- [ ] An architecture test fails if any non-wiring code imports a concrete adapter class.
- [ ] Contract tests exercise the stubs through the interfaces with in-memory fakes (no live services).

## Blocked by

- `01-project-skeleton`
