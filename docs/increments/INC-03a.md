# INC-03a: Board compositions

Spec: [`.work/specs/SPEC-INC-03.md`](../../.work/specs/SPEC-INC-03.md), the INC-03a section, with
decisions 1 to 12 taken under [ADR-0025](../adr/0025-increments-proceed-without-approval.md).
Branch: `inc/03a-board-composition`, from `main` at `5372f49` (INC-02 complete, PR #26). The tool
selection harness, also 03a in the spec, ships separately as 03a2 (decision 12).

## 1. Goal and vision link

Give the assistant (03b) a way to change a board that a person can see and take back: a whole board
proposed in one request, shown as a diff, applied in one change, and undone. Serves **agents are first
class users of the same resources**: the composition is an ordinary resource with links, governed by
the same lifecycle engine and `AccessPolicy` as boards, usable by a person's client and an agent alike.

## 2. What was built

| Piece | Contents |
| --- | --- |
| `/boardComposition` | Propose (`POST`, `201`), read, list (the author's own, newest first, with `fields`, filters, paging), and `POST /{id}/apply`, `/reject`, `/undo` |
| The proposal | The whole board: title, description, rows, and each row's gadgets by column. Ids keep what stays; no id means new. Checked against the board, with JSON Pointers on every mistake |
| The diff | `changes`: `retitleBoard`, `describeBoard`, `addRow`, `changeRowLayout`, `removeRow`, `addGadget`, `moveGadget`, `changeGadget`, `removeGadget`, each naming its row, gadget, and before and after |
| Lifecycle | `PROPOSED` to `APPLIED` or `REJECTED`, `APPLIED` to `UNDONE`: State pattern behind `LifecycleEngine`, the port's second implementation |
| Apply and undo | Apply replaces the board's details, rows, and gadgets in one save at `baseVersion` (`Board.withShape`), or creates the board; undo puts the previous shape back as a new version while the board is at `appliedVersion`, or removes a board the composition made |
| Links | `arm:board`, `arm:apply`, `arm:reject`, `arm:undo`, present only when the state accepts them and the author may change the board (`BoardCompositionLinks`) |
| Problem | `composition-out-of-date` (409), with `current`, `composition`, and the transitions still open as remediation links |
| Storage | In memory, and PostgreSQL (`V6`, proposal, diff, and previous board as JSONB); both pass one contract |

## 3. Diagrams changed

New [board composition lifecycle](../architecture/state/board-composition.svg), written from
`BoardCompositionLifecycle` by `BoardCompositionLifecycleTest`. The board module's documentation
(`module-board.adoc`) and the pattern catalog list the new types.

## 4. Decisions

Decisions 2 to 8, 11, and 12 in the spec: the proposal is the whole board; apply is one save at the
version proposed from; a stale composition is its own problem; undo is a new change, not a rewind; a
composition is private to its author; proposing needs `board:edit`; no composition events yet; no
`If-Match` on a composition's transitions (its state is the precondition); 03a ships in two pull
requests.

## 5. Evidence

- Backend: the full suite passes locally on Linux with Docker (PostgreSQL included), 22 tests of them
  new:
  - `BoardCompositionApiTest` (5): a new board proposed, applied, and undone; an existing board
    reshaped, keeping its Notes gadget's id, and undone to its exact old layout; a board changed after
    the proposal refuses the apply with `composition-out-of-date` and is left alone; Bob cannot see or
    apply Alice's composition, cannot propose for her board (404), and as a Viewer is refused (403);
    unknown ids and layouts are named by pointer.
  - `BoardDiffTest` (5), `BoardCompositionLifecycleTest` (3), the repository contract (3, in memory and
    PostgreSQL).
- `HttpFileTest` replays the new walkthrough `board-composition.http` (12 requests).
- `ProblemCatalogTest`, `PatternCatalogTest`, and `ModularityTest` pass; `check-svg.sh` is up to date.
- GitHub checks: on the pull request.

## 6. Not done and why

- **The assistant using it:** 03b, next. Nothing calls `/boardComposition` but its own tests and the
  walkthrough yet.
- **Composition events:** none until a module listens (decision 8).
- **Old proposals are kept forever:** nothing expires them yet; a cleanup is worth adding when they
  are made by the assistant in volume.
- **Gadget types are not checked** against the gadget library: the backend has no library of its own
  until 03b.

## 7. Next increment's entry criteria

03a2 (the tool selection harness) can merge in either order with this. 03b starts once both are
merged: `compose_board` calls `BoardCompositionService.propose`.

Size: about 2,300 changed lines (production 1,150, a third of it Javadoc; tests 460; docs, help, spec,
and this report 700), over the 1,500 guideline; see decision 12 for why it was not split further.
