# Triage Labels

The skills speak in terms of five canonical triage roles. In this repo's
local-markdown tracker, the role is recorded as a `Status:` line near the top of
each issue/PRD file.

| Canonical role     | `Status:` value   | Meaning                                  |
| ------------------ | ----------------- | ---------------------------------------- |
| `needs-triage`     | `needs-triage`    | Maintainer needs to evaluate this issue  |
| `needs-info`       | `needs-info`      | Waiting on reporter for more information |
| `ready-for-agent`  | `ready-for-agent` | Fully specified, ready for an AFK agent  |
| `ready-for-human`  | `ready-for-human` | Requires human implementation            |
| `wontfix`          | `wontfix`         | Will not be actioned                     |

When a skill mentions a role (e.g. "apply the AFK-ready triage label"), write the
corresponding `Status:` value.
