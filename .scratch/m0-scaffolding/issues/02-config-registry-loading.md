# 02 — Config & Registry loading

Status: ready-for-agent
Type: AFK

## Parent

`.scratch/m0-scaffolding/PRD.md`

## What to build

Load and validate `forgelight.yaml` into an immutable **Registry** model. The
Registry declares: repos (remote, **role** ∈ {service, client, contracts,
qa-automation, knowledge}, check command), environments (name, base URL,
deployment-detection method), concurrency caps (global + per-story), a per-story
cost ceiling, model-per-role routing, branch/commit naming policy (ADR-0019
defaults), and the Jira-workflow-state mapping. An optional per-repo
`team-conventions.yaml` reference is parsed into a model but not consumed. Loading
is fail-fast: a malformed or invalid config produces a precise, location-aware
error. Surfaced through a CLI path that loads and validates a given config and
reports success or the specific errors.

## Acceptance criteria

- [ ] A valid `forgelight.yaml` parses into an immutable Registry with all sections populated.
- [ ] Unknown role, missing required repo field, or malformed YAML yields a precise, location-aware error — not a generic parse failure.
- [ ] Branch/commit policy defaults to ADR-0019 (`forgelight/story|slice/<KEY>`, `REF: <STORY-KEY>`) when unspecified.
- [ ] Environments, concurrency caps, cost ceiling, model-per-role, and the Jira-state mapping are all represented in the model.
- [ ] A `team-conventions.yaml` reference parses without error and is exposed but unused.
- [ ] Tests use valid and invalid YAML fixtures and assert the parsed model or the specific validation error.

## Blocked by

- `01-project-skeleton`
