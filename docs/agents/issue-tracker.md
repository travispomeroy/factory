# Issue tracker: Local Markdown

Issues and PRDs for this repo live as markdown files in `.scratch/`.

## Conventions

- One feature per directory: `.scratch/<feature-slug>/`
- The PRD is `.scratch/<feature-slug>/PRD.md`
- Implementation issues are `.scratch/<feature-slug>/issues/<NN>-<slug>.md`, numbered from `01`
- Triage state is recorded as a `Status:` line near the top of each file (see `triage-labels.md`)
- The slice dependency graph (`Blocked by`) is recorded in each issue file; for a feature with multiple slices, blockers reference other issue files by `<NN>-<slug>`
- Comments and conversation history append to the bottom of the file under a `## Comments` heading

## When a skill says "publish to the issue tracker"

Create a new file under `.scratch/<feature-slug>/` (creating the directory if needed).

## When a skill says "fetch the relevant ticket"

Read the file at the referenced path. The user will normally pass the path or the issue number directly.

> Note: This is the tracker for **ForgeLight's own development**. It is unrelated
> to the Jira/GitLab integrations ForgeLight (the product) will drive for customer
> stories. When a real remote project is stood up for factory development, re-run
> the setup to switch trackers.
