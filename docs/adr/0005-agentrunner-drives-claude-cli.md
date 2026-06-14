# AgentRunner drives the `claude` CLI as a subprocess

The v1 `AgentRunner` implementation launches Claude Code via the `claude` CLI as
a subprocess (`ProcessBuilder` → `claude -p --output-format stream-json`),
because there is no first-party Java Claude Agent SDK ([[0004-java-spring-shell-stack]]).

- **Usage & cost** for the receipt's dollar figure are parsed from the CLI's
  `stream-json` output (`total_cost_usd`, token breakdown).
- **Model per role** (the FinOps lever) is the `--model` flag per invocation.
- **CWD** is the workspace root ([[0002-uniform-parent-dir-workspace]]).
- The **inner agentic loop** is Claude Code's own (bounded by max turns +
  timeout). ForgeLight owns only the **outer verify-and-continue loop**: run the
  repo's checks/critic after a run, and if not done, re-invoke with the failures
  as feedback. The "completion signal" is "agent stopped AND checks pass," not a
  sentinel string.

The rejected alternative — calling the Anthropic Java SDK (raw Messages API) and
hand-building the agent loop — was rejected because it discards Claude Code's
agentic harness, the sandcastle lineage, and the Pocock skills' native home.

## The two hooks (deliberately different mechanisms)

- **Out-of-scope-write detection** (escalated gate, decision #10) → a
  `PreToolUse` hook configured in Claude Code's `settings.json`, kept
  **stateless**: the orchestrator writes the slice's declared-repo allowlist into
  the workspace (e.g. `.forgelight/slice.json`); the hook script checks the
  tool's target path against it, emits a `deny`, and drops a marker file the
  orchestrator polls. No live IPC back to the JVM.
- **Conventional-commit validation** (§3.2) → a real `commit-msg` **git hook**
  installed into each worktree at creation. Git-native and language-agnostic; it
  validates the actual commit message however the agent issues the commit,
  rather than parsing an opaque `git commit` Bash string.
