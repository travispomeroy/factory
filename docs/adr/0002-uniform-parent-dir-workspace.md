# Uniform parent-dir workspace layout

A workspace is always a parent directory containing one git-worktree
subdirectory per touched repo, even when a slice touches only one repo:

```
.forgelight/workspaces/PAY-1384/     ← workspace dir = Executor contract
├── platform-protos/                 ← worktree on slice/PAY-1384
├── checkout-service/                ← worktree on slice/PAY-1384
└── web-client/                      ← worktree on slice/PAY-1384
```

- **Agent CWD is the workspace root.** A single Claude Code agent is launched
  at the parent and operates across all repo subdirs, giving one agent full
  visibility to cut a coherent multi-repo tracer bullet.
- **`AGENTS.md` is orchestrator-injected, not discovered.** The orchestrator
  concatenates the relevant `AGENTS.md` content into the prompt. The agent never
  walks the tree to find it — upholding the "slice agents receive, never search"
  invariant and keeping the token budget controlled.
- **Uniform even at N=1.** A single-repo slice is still a parent dir with one
  subdir. The trivial extra nesting buys a single Executor-contract shape, which
  is what lets the future Docker executor slot in rather than be a rewrite.

## Consequences

- There is no ambient single `.git` at the agent's CWD. Every git operation must
  target an explicit repo subdir (`git -C <repo>` / `cd`). This is a
  prompt-discipline and tooling concern and interacts with the
  commit-validation hook, which must run per-repo from a parent CWD.
- Per-repo operations from `AGENTS.md` (codegen, checks) run inside each repo
  subdir, not at the root.
