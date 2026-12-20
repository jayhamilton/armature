# INC-02c1: Core reads links and queues transitions

Spec: [`.work/specs/SPEC-INC-02.md`](../../.work/specs/SPEC-INC-02.md), the INC-02c section (02c1),
with decisions 12 to 14 taken under [ADR-0025](../adr/0025-increments-proceed-without-approval.md).
Branch: `inc/02c1-core-links-and-transitions`, from `main` at `ae7bb04` (INC-02b merged, PR #24).

## 1. Goal and vision link

Give both hosts one place to learn what a person may do with a board, read from the links the server
sends since INC-02a, and one way to fire a transition that works offline like every other change.
Serves **No assumptions**: the core never copies the server's lifecycle or permission rules; removing
`arm:lock` on the server removes `lock` from what the core offers.

## 2. What was built

| Piece | Contents |
| --- | --- |
| Links in the copy | `BoardResource` and `GadgetInstanceResource` carry `_links`. After a change is accepted, a board in the server's answer replaces the local one when nothing else for it is waiting, and otherwise lends its `state` and `_links` |
| `boardActions(board)` | The `configure`, `remove`, `share`, `publish`, `discard`, `lock`, `unlock`, `archive` a board's links offer. A board no server has answered with offers `configure` and `remove`, as the hosts do today (decision 13) |
| `transitionBoard` | A queued change that posts to `/board/{id}/{transition}` with `If-Match`. Applied locally it keeps the state and withdraws every action until the server answers (decision 14). `BoardSync.transition` and `HostBoardRepository.transition` refuse one the links do not offer |
| Hosts' repository | `actionsOf(boardId)` and `transition(boardId, name)`; `onAnswered`, so `HostSync` redraws the screens when a server's answer changes what a board offers |
| Board editing machine | XState: `editable` (`open`, `guarded`), `readOnly`, `transitioning`, driven by the board's actions; `startBoardEditing` gives hosts a handle without XState's types. The guard is the hosts' existing "lock while I look" toggle |
| Fake server | Offers `_links`, the five transitions, `board-read-only`, and withholding a relation, for core's tests and the conformance suite |

## 3. Diagrams changed

New [board editing](../architecture/state/board-editing.svg) state diagram, written from the XState
machine by `board-editing-diagram.test.ts` (`machine-diagram.test-support.ts` turns any machine into
PlantUML), so the build fails when the two differ.

## 4. Decisions

Decisions 12 to 14 in the spec: 02c is split into core and hosts; a board without links keeps today's
behaviour; a queued transition offers nothing until the server answers.

## 5. Evidence

- Core: 112 tests pass (`npm test` in `web/packages/core`), 13 of them new:
  - `board-transitions.test.ts` (6): links arrive with the first answer; a lock queued offline keeps
    the state and offers nothing, then takes the server's `LOCKED` and `unlock`; a transition the links
    do not offer is refused and never sent; later local edits survive the server's answer; a stale
    transition stops as a conflict and a reload brings the server's state and links.
  - `board-actions.test.ts` (3), `board-editing-machine.test.ts` (3), `board-editing-diagram.test.ts` (1).
- The React host typechecks against the new core. The pattern catalog and `check-svg.sh` (31
  diagrams) are up to date.
- GitHub checks: on the pull request.

## 6. Not done and why

- **The hosts' screens** (toolbar actions, read only boards, the conformance scenario, the
  `armature-add-lifecycle` skill): INC-02c2, next.
- **Gadget links:** the hosts use the board's `configure` for its gadgets, which is the server's own
  rule for `arm:configure` on a gadget instance; reading each gadget's links waits for a gadget that
  differs from its board.

## 7. Next increment's entry criteria

INC-02c2 starts from this merge: hosts call `actionsOf`, `transition`, and `startBoardEditing`.

Size: about 760 changed lines (core 430, tests 250, docs, spec, and this report 80), under the 1,500
guideline.
