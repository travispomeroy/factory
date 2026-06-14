# 07 — Multi-repo worktree / workspace manager

Status: ready-for-agent
Type: AFK

## Parent

`.scratch/m0-scaffolding/PRD.md`

## What to build

The multi-repo worktree/workspace manager — the fiddliest, most load-bearing M0
component. It creates a **workspace** as a parent directory with one git worktree
per touched repo (uniform even at N=1, ADR-0002), each worktree on
`forgelight/slice/<KEY>` cut from `forgelight/story/<KEY>`. It installs the
`commit-msg` hook and the `PreToolUse`/allowlist config **workspace-local**
(ADR-0024). It supports list and prune, and records workspaces/worktrees in the
store.

## Acceptance criteria

- [ ] Creating a workspace produces a parent directory with one worktree per repo on the correct branches.
- [ ] The single-repo case still produces a parent directory plus one worktree subdir (uniform shape).
- [ ] The `commit-msg` hook and allowlist config are written inside the workspace, not host-global.
- [ ] List returns active workspaces; prune removes a workspace and its worktrees and updates the store.
- [ ] Tests run against real throwaway git repos in temporary directories.

## Blocked by

- `03-sqlite-store-foundation`
