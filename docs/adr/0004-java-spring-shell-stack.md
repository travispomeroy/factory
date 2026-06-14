# Stack: Java 25 + Spring Shell (not TypeScript)

ForgeLight is built on **Java 25 (LTS)** with **Spring Shell** for the CLI
command surface, reversing the original `design.md §11` choice of
TypeScript/Node.

## Why

- **Team fluency.** The team is a Java backend-services team, deeply fluent in
  the Java/Spring ecosystem. The factory lives in their native stack for its
  whole lifetime; that fluency applies across the entire codebase.
- **The Forge (M7) is a Spring Boot service anyway** — multi-tenant, SSO, REST
  API. Java/Spring is a stronger host for the eventual server than Node.
- **Orchestration is blocking-I/O-heavy** (waiting on many concurrent agent
  subprocesses, git, Jira/GitLab calls). Java 25 virtual threads fit this
  workload well.

## The TypeScript trade-off, and why it doesn't win

The Claude Agent SDK ships for TypeScript/Python but **not Java**. This looked
like a reason to pick TS, but the gap is **ergonomic, not capability**: the
Agent SDK is itself a subprocess wrapper around Claude Code, so the agent runs
as a subprocess either way. Everything (hooks, permission modes, MCP, skills,
model routing, usage/cost) is reachable from the `claude` CLI. The only thing TS
buys is in-process typed ergonomics, and that is **localized to one seam**
(`AgentRunner`) — a few hundred lines written once. It does not justify building
the whole factory in a non-native stack. See [[0005-agentrunner-drives-claude-cli]].

## Consequences

- No `npx`-style single-command launch. For fast-startup distribution, use
  **GraalVM native-image** to produce a native `forgelight` binary (Spring
  supports it). Java 11+ single-file source execution does **not** fit — the app
  is a multi-class Spring Shell app with a Spring context and real dependencies.
- The sandcastle lineage is reused as **ideas reimplemented in Java** (worktree
  isolation, bounded loop, prompt templating, lifecycle hooks, timeouts), not
  code reused.
- The Pocock skills (`grill`/`to-prd`/`to-issues`) are unaffected — they run
  inside Claude Code regardless of host language.
- Config format moves from executable `forgelight.config.ts` to a
  Spring-idiomatic file (YAML). Exact format is a follow-up decision.
