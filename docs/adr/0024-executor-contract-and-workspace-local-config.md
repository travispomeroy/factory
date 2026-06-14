# Executor contract precision + workspace-local config discipline

"A workspace directory is the only coupling" is true for **state** but false as a
literal interface claim — the invocation and env still cross the boundary as
parameters, and hooks/network are couplings unless deliberately handled.

## The precise contract

```
execute(workspaceDir, agentInvocation, env) -> runResult
```

- **workspaceDir** carries all *state* — code, git state, worktrees, and (per the
  discipline below) all agent configuration.
- **agentInvocation** (the `claude` command, prompt, `--model`) and **env**
  (Anthropic key — [[0010-agent-credentials-two-axes]] axis 1 — plus any
  build-scoped token) are parameters.
- **runResult** = process result (exit, stream-json usage/cost) + the workspace's
  resulting git state.

"Only coupling" holds for *stateful* coupling, which is the part that determines
whether a second executor slots in.

## Discipline (enforce from M0/M1): all agent config is workspace-local

For a future Docker executor that bind-mounts only the workspace to work
unchanged, **no agent configuration may live host-global**:

- `PreToolUse` allowlist hook config → `.claude/settings.json` **inside the
  workspace**.
- `commit-msg` conventional-commit hook → the worktree (or `core.hooksPath`
  pointing into the workspace).
- Allowlist → `.forgelight/slice.json` in the workspace (already).

If early code reaches for host-global `~/.claude` settings, Docker will not slot
in. This is free now and a painful retrofit later, so it is an M1 hook-wiring
constraint enforced years before the Docker executor exists
([[0005-agentrunner-drives-claude-cli]]).

## Network/registry access is per-executor static config, not the contract

Build network/private-registry access differs by executor (host network locally;
a configured network/registry mount in Docker). It is **static executor setup**,
not per-run state, so it legitimately sits outside the workspace-dir contract
rather than being forced into it.
