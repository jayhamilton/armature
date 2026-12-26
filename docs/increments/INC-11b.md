# INC-11b: Each row its own width

Spec: [`.work/specs/SPEC-INC-11.md`](../../.work/specs/SPEC-INC-11.md). Branch: `inc/11b-row-width`.

## 1. Goal and vision link

The owner could set the width of a whole board only. Now a wide chart row and a narrow text row can share a board.
Serves **deliver anywhere**: the width is part of the board, so it is the same in every browser and both hosts.

## 2. What was built

| Piece | What it does |
| --- | --- |
| `BoardRow.contentWidth`, `V16__board_row_width.sql` | A row's own width: `full`, `normal`, or `narrow`. Null, as for every existing row, means the board's |
| `/board/{id}/row` | `contentWidth` on create, read, and patch; adding it as `null` gives the row back to the board. Another value is refused at `/contentWidth` |
| Board compositions | A proposal that leaves a row's width out keeps it; one that changes it shows a `changeRowWidth` line; undo restores it |
| Core | `changeRowWidth`, a change kind sent like any other; `replaceRows` carries a width along when its row moves |
| Both panels | One view in place of two tabs: the board's width, the rows, then the selected row's columns and width. A row with its own width says so in the list. Choices are real buttons, with names, usable from the keyboard |

## 3. Diagrams changed

None.

## 4. Decisions

1. **Null means "the board's"**, so no stored row changes and every existing board looks as it did.
2. **One column in a row set to Full fills the row.** Under a Full board, that layout keeps its 75% as before.

## 5. Evidence

- Conformance: `layout.spec.ts`, "each row takes its own width, or follows the board", on both hosts, reload included.
- Backend: `RowAndGadgetInstanceApiTest.aRowTakesItsOwnWidthAndGivesItBack`,
  `BoardDiffTest.aCompositionKeepsARowsWidthUnlessItProposesAnother`, and the repository contract with a row that has
  a width, which runs on PostgreSQL in CI.
- Core: `host-boards.test.ts`, widths kept, moved with their row, and given back.

## 6. Not done and why

- The assistant's own tools do not offer row widths; it keeps those that are set.
- The toolbar follows in 11c.

## 7. Next part's entry criteria

11b merged on green checks.
