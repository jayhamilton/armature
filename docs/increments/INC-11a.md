# INC-11a: A layout panel that keeps up

Spec: [`.work/specs/SPEC-INC-11.md`](../../.work/specs/SPEC-INC-11.md). Branch: `inc/11a-live-layout-panel`.

## 1. Goal and vision link

The owner reported that the Board Layouts panel, above all in React, did not show a row just added or a gadget just
removed until the page was reloaded. Serves **deliver anywhere**: both hosts now show the same, current board.

## 2. What was built

| Piece | What it does |
| --- | --- |
| React `board-on-screen.ts` | The one board being shown, as an observable. The board draws it; the layout panel derives its rows, counts, layout, and width from it and keeps only which row is selected |
| React `Board.tsx` | Changes a copy of the board and saves it once, no longer inside a state updater, which React runs twice in development |
| Angular `board.component.ts` | Announces a change of rows whenever the board on screen changes, gadgets added, moved, and removed included |
| Both, row grids | Columns are fractions of the row, so two halves and the gap between them no longer add up to more than the row |
| Both, the panel | Removing a row above the selected one keeps the same row selected; the drag handle and the layout pictures have accessible names |

The cause in React: the panel waited for a "rows changed" event that the board never sent. That event is gone there.

## 3. Diagrams changed

None.

## 4. Decisions

The panel derives instead of copying (spec, decision 3).

## 5. Evidence

`web/conformance/tests/layout.spec.ts`, four scenarios run against both hosts: rows added, laid out, removed, and
still so after a reload; gadget counts; dragging a row; columns that fit. All four failed on React before the change.
The whole suite passes on both hosts, and Angular's unit tests pass.

## 6. Not done and why

- In Angular an open side panel still covers the board, so gadgets cannot be changed while it is open. The panels'
  behavior is not part of this change.
- The row width (11b) and the toolbar (11c) follow.

## 7. Next part's entry criteria

11a merged on green checks. 11b gives each row its own width.
