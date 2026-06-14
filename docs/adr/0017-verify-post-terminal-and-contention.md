# Verify is a detached post-terminal phase; v1 cannot fully distinguish defects from env interference

## Post-terminal, detached lifecycle

The story goes terminal when the last **feature** MR merges
([[0016-publish-mr-gate-and-merge-order-enforcement]]); the QA MR is deferred. So
`forgelight verify` (post-deploy, manual in M5) operates on a **closed story**.
Its only write-backs, none of which reopen the terminal story:

1. **Amend the receipt in place** across the terminal boundary — posted "pending
   verify" at publish, finalized when verify completes, with verify-phase
   escalations folded into the **final** autonomy score. Consequence: a story's
   autonomy grade is **not final until after it is terminal** (terminal ≠ graded).
2. **File linked defect issues** — issues, not comments, because a terminal story
   can't be meaningfully commented-and-acted-on, and a linked defect can be
   re-handed to ForgeLight as a bug story (§3.5).
3. **Raise the deferred QA MR** — arrives late; merging it does not reopen the
   story.

## Contention discriminator (#17) and its honest limit

`@pending <STORY-KEY>` tests run against the live env. Failure handling:

- **Reproducible across the retry (fails both times)** → file a defect.
- **Non-reproducible (passes on retry, or a different error each time)** → label
  `environment-suspect`, do not file.

**The unsolved case, stated explicitly:** a failure can be reproducible and still
be cross-story interference (another story's concurrent deploy broke the shared
dev env). v1 is single-player — ForgeLight does not know what else deployed — so
it **cannot** reliably distinguish "my reproducible defect" from "someone else's
reproducible breakage." Retry-once does not catch persistent interference.

v1 does not pretend to solve this. It contains it:

- The discriminator handles flakiness (the common case).
- A filed defect carries **full evidence** (which assertion, what the system
  returned) and is a **linked issue a human triages**, never auto-fixed — so a
  false-positive-under-contention defect is caught by human triage ("that's
  service-B's 500, not my change"), not silently shipped.
- The real fix — **per-story ephemeral environments** — is the post-Docker
  ambition and the only thing that dissolves the problem. v1 accepts the limit.
