# INC-12c: One grid for the whole board

Spec: [`.work/specs/SPEC-INC-12.md`](../../.work/specs/SPEC-INC-12.md). Branch: `inc/12c-shared-grid`, on 12b.

## 1. Goal and vision link

A row's own width (INC-11b) overrode the board's, so changing the board's width seemed to do nothing. The owner wanted
it for something else: a gadget that spans the columns of the row below. Serves **deliver anywhere**.

## 2. What was built

- **One grid of twelve columns** that every row shares. A layout is a set of spans, such as 8 and 4, so columns line up
  from row to row.
- **The board's width** applies to every row. A row no longer has its own.
- **Layouts:** 70/30 became two thirds and one third, which fits over three columns. The two single column layouts
  became one. Masonry is now called four equal columns.
- **Rows** are as far apart as columns are, and the panel draws each layout's picture from its spans.

## 3. Diagrams changed

None.

## 4. Decisions

In the spec: a grid and not flexbox, stored layout names stay, the API keeps a row's width, and the gap between rows.

## 5. Evidence

`row-layouts.test.ts` in core: every layout fills the grid. `layout.spec.ts` measures, on both hosts and at each board
width, that one column spans three and that two thirds spans two of three.

## 6. Not done and why

- **A row's `contentWidth` is still in the API and the database.** Dropping it deletes stored data, so the owner decides.
- **Gadgets that span several rows,** and placing gadgets freely.

## 7. Next part's entry criteria

The next part is the owner's to choose.
