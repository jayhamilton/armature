# 25. Increments proceed without waiting for the owner's approval

## Status

Accepted (decided by the owner on 2026-12-20: "Update any of the plans so that I don't have to
approve every change. Move forward without my approval."). Changes the working process in
`CLAUDE.md` and guardrails 1 and 7 of the plan.

## Context and Problem Statement

Until now every increment stopped twice for the owner: once to approve its spec, and once to merge
its pull request. Each spec listed its open choices, and in practice the owner took the recommended
option every time (INC-01b, INC-01c, INC-01c2). The stops cost a day or more per increment and
added little the reports and diagrams do not already show afterwards. How can increments keep
their discipline (spec first, small, checked, reported) without waiting on the owner?

## Decision Drivers

- Keep everything that makes an increment reviewable: the spec, the size guardrail, the checks,
  and the report.
- The owner must be able to see and reverse any choice made on their behalf.
- Never take a step that costs money, reaches outside the repository, or cannot be undone without
  the owner.

## Considered Options

1. Keep both stops (approve the spec, merge by hand).
2. Keep the merge by hand, drop the spec approval.
3. Drop both stops; green checks gate the merge, and the owner reviews after it.

## Decision Outcome

Option 3.

- A spec is still written first. Where there is a real choice, the recommended option is taken and
  recorded under "Decisions taken", with the reason and the alternatives, so it can be revisited.
- The increment is built on its own branch and pull request, and merged with a merge commit only
  when every GitHub check is green. The next increment in the plan follows.
- Work stops and goes to the owner when a check still fails after a reasonable fix, when it needs a
  secret, a paid service, a new external account, a dependency the plan does not list, or anything
  outside the repository, when a step cannot be undone, or when the plan runs out or needs a product
  decision only the owner can make.

### Consequences

- Good: increments land as fast as checks allow, and every choice is still written down.
- Good: the size guardrail matters more, not less: a small increment is easy to review after the fact.
- Bad: a choice the owner would have made differently is found after the merge, and is fixed by a
  later increment instead of before the build.
- Bad: the checks are now the only gate, so a gap in the tests reaches `main`. The architecture
  review skill and the increment report remain the safety net.

## More Information

`CLAUDE.md` ("How work happens here"), `docs/plan/armature-plan.md` ("Guardrails against GenAI
slop"), ADR-0001.
