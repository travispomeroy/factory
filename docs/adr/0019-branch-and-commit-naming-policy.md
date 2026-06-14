# Branch and commit naming policy (configurable, top-level keys only)

Default conventions for branch names and commit messages, overridable as org
policy. Revises §3.2 / CLAUDE.md, which previously put the **slice** key in
commit messages.

## Branch naming

- Story branch: **`forgelight/story/<STORY-KEY>`**
- Slice branch: **`forgelight/slice/<SLICE-KEY>`**

The `forgelight/` prefix namespaces factory branches (`git branch --list
'forgelight/*'`). The slice key still lives in the slice branch name, so Jira's
GitLab integration surfaces the branch on its subtask.

## Commit messages

```
type(scope): description

REF: <STORY-KEY>
```

- The Jira key is a **`REF:` trailer** at the bottom, not an inline `[<KEY>]`.
- The REF is **always a top-level work-item key** (story / bug / defect / spike),
  **never a subtask (slice) key.**

### Why top-level only (reversing §3.2's slice-key decision)

git-side rollup is the inverse of Jira-side. In Jira, subtask→story is "one click
up"; in git, rolling all of a story's commits together via subtask keys requires
knowing the whole subtask set — noisy and hard. With `REF: <STORY-KEY>` on every
commit, story rollup is a trivial `git log --grep`. Slice traceability is **not
lost** — it moves to the branch name (`forgelight/slice/<SLICE-KEY>`), which
Jira's integration still associates to the subtask. Net: commits roll up to the
story; branches associate to subtasks. This supersedes the per-commit slice
traceability rationale in [[0016-publish-mr-gate-and-merge-order-enforcement]]'s
preserve default (preserve still holds; the in-commit key is just the story's).

## Configurable as org policy

Branch-naming and commit-message format are **defaults**, overridable via
`forgelight.yaml` for orgs with their own standards. The `commit-msg` hook
([[0005-agentrunner-drives-claude-cli]]) validates against the **configured**
format — keyed by branch (`forgelight/story/*` requires the story key,
`forgelight/slice/*` the slice key in its branch name; both commit to the story
REF) — not a hardcoded one.

## Plan-phase commits

Plan-phase doc commits (CONTEXT.md, ADRs, knowledge repo) land on the story
branch with the story REF, author = agent, human as co-author, committed at the
natural per-doc-change boundary (the event log carries finer legibility). If a
story is abandoned in plan, `forgelight clean` salvages them as one docs-only MR
per repo with doc commits, plus a knowledge-repo MR.
