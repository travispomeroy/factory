# Wave scheduling: parallel by default, conflicts handled at merge

Waves are scheduled by topological order over the `blocked-by` graph. The §3.2
"avoid same-repo slices likely to touch overlapping areas" heuristic is
**dropped** — it requires knowing which files a slice will modify before the
agent has run, which is unknowable, and it was trying to prevent a merge-time
rebase cycle that is cheap in the common case.

## The distinction that justifies this

- **Development time** is isolated by git worktrees (one worktree per touched
  repo per slice). Same-repo parallel development is conflict-free — separate
  directories, separate branches.
- **Merge time** is the only place same-repo parallelism can cost anything: both
  slice branches merge into the same story branch, so overlapping edits conflict
  when the *second* slice merges. This is already handled — merges are serialized
  per repo with a rebase-agent resolving against the updated story branch,
  escalating only when it genuinely cannot (§3.3).

This is consistent with the design's own stance that parallel same-repo
conflicts are a "normal outcome," i.e. a parallel-by-default philosophy.

## Decision

- Development is always parallel within a topological wave (same- or cross-repo).
- Merges stay serialized per repo; the rebase-agent is the conflict safety net.
- `sameRepoParallelism: parallel | serialize` is a config knob, **defaulting
  parallel**. Serialize is held in reserve for repos/stories whose real-world
  conflict rate proves high.

## Consequence

Parallel-by-default can produce more ambers early if a team writes many
genuinely-overlapping same-repo slices. That is treated as a **decomposition
signal** the autonomy score should surface (§9), not something to hide by
serializing.
