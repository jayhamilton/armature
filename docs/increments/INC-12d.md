# INC-12d: Row widths are deleted

Spec: [`.work/specs/SPEC-INC-12.md`](../../.work/specs/SPEC-INC-12.md). Branch: `inc/12d-drop-row-width`, on 12c.

## 1. Goal and vision link

12c made every row as wide as its board and left the saved row widths to the owner, who asked for them to be deleted.

## 2. What was built

- **Database:** a migration drops the column. The saved widths are gone for good once it has run.
- **API:** a row has no `contentWidth`. This breaks a client that sends one in a `PATCH`: it gets `invalid-patch`.
  The board's own `contentWidth` is unchanged.
- **Core and hosts:** nothing reads or sends one. A row width change still queued in a browser is dropped.

## 3. Diagrams changed

None.

## 4. Decisions

In the spec: saved proposals are left as they are.

## 5. Evidence

`RowAndGadgetInstanceApiTest.aRowHasNoWidthOfItsOwn`, `board-sync.test.ts`, and the board repository tests, which run
the migration against PostgreSQL.

## 6. Not done and why

- A board kept only in a browser may still hold an old row width. Nothing reads it.

## 7. Next part's entry criteria

The next part is the owner's to choose.
