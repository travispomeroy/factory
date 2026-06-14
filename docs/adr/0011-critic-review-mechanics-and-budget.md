# Critic review mechanics and what the review budget counts

## Diff assembly (receive, never search)

The orchestrator assembles the critic's context — it does not let the critic
search. For a multi-repo slice that is `git diff story-branch...slice-branch`
**per repo, concatenated**, plus acceptance criteria, the PRD, and the slice's
`knowledge-refs` ADRs/patterns ([[0008-plan-time-knowledge-curation]]).

**One critic per slice, not per repo.** The slice is a single coherent tracer
bullet, so the critic must see all repos' diffs together to judge cross-repo
coherence (e.g. did the client change match the contract change?). The critic is
a fresh, adversarial agent instance — never the implementer self-reviewing.

## Order: checks first, then critic

The registry's per-repo **automated check command** (lint/test/build) runs
**before** the critic — deterministic, cheap, fail-fast. A frontier critic run
is not spent on a slice that does not compile. Failed checks route straight back
to the implementer.

## Review budget counts every send-back

A "cycle" of the default-3 review budget is **any send-back to the implementer —
failed automated check OR critic rejection alike**. Each send-back costs an
implementer re-run; the budget bounds wasted re-work before escalating.

Consequence (a feature, not a bug): **flaky tests consume the budget too**, so a
slice looping on a non-deterministic check exhausts its budget → escalated gate →
amber. This is correct: it turns ambient repo pain a team routes around into a
named, reasoned escalation ("exhausted review budget — `…Test.shouldSettle`
failed 3/3 non-deterministically"). ForgeLight becomes an involuntary
flaky-test detector — surfacing a pre-existing codebase-health problem, not
feedback about how to use the factory. The exempt-checks alternative was rejected
because it would hide that signal and let a slice loop forever on a flaky test.

Flaky-test remediation stays a **human-read signal** (via the autonomy score's
reasons, §9) in v1, not an auto-proposed retro MR — quarantining a test is a
riskier auto-proposal than an `AGENTS.md` note.
