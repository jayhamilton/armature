import assert from "node:assert/strict";
import { describe, it } from "node:test";

import { describeSlot, moveDirectionOf, moveToSlot, slotOf, stepSlot, type MoveDirection, type MovableRow } from "./gadget-move.js";

/** Row 1: [1, 2] [3]. Row 2: one empty column. */
const board = (): MovableRow[] =>
  [[[1, 2], [3]], [[]]].map((columns) => ({ columns: columns.map((ids) => ({ gadgets: ids.map((instanceId) => ({ instanceId })) })) }));
const ids = (rows: MovableRow[]) => rows.map((row) => row.columns.map((column) => column.gadgets.map((gadget) => gadget.instanceId)));
const walk = (id: number, ...directions: MoveDirection[]) =>
  directions.reduce((slot, direction) => stepSlot(board(), id, slot, direction), slotOf(board(), id)!);

describe("moving a gadget", () => {
  it("goes down through its column, then into the next row, and stops at the end", () => {
    assert.deepEqual(walk(1, "down"), { rowIndex: 0, columnIndex: 0, index: 1 });
    assert.deepEqual(walk(1, "down", "down"), { rowIndex: 1, columnIndex: 0, index: 0 });
    assert.deepEqual(walk(1, "down", "down", "down"), { rowIndex: 1, columnIndex: 0, index: 0 });
    assert.deepEqual(walk(1, "up"), { rowIndex: 0, columnIndex: 0, index: 0 });
  });

  it("comes back up to the end of the row above", () => {
    assert.deepEqual(walk(3, "down", "up"), { rowIndex: 0, columnIndex: 0, index: 2 });
  });

  it("goes sideways at the same height where the column is that long, and not past the edge", () => {
    assert.deepEqual(walk(2, "right"), { rowIndex: 0, columnIndex: 1, index: 1 });
    assert.deepEqual(walk(3, "left", "left"), { rowIndex: 0, columnIndex: 0, index: 0 });
  });

  it("moves it once, and says when nothing moved", () => {
    const rows = board();
    assert.equal(moveToSlot(rows, 1, { rowIndex: 0, columnIndex: 0, index: 1 }), true);
    assert.deepEqual(ids(rows), [[[2, 1], [3]], [[]]]);
    assert.equal(moveToSlot(rows, 1, slotOf(rows, 1)!), false);
    assert.equal(moveToSlot(rows, 1, { rowIndex: 5, columnIndex: 0, index: 0 }), false);
    assert.equal(moveToSlot(rows, 9, { rowIndex: 0, columnIndex: 0, index: 0 }), false);
  });

  it("says a slot in words and reads arrow keys", () => {
    assert.equal(describeSlot(board(), 1, { rowIndex: 0, columnIndex: 1, index: 1 }), "row 1, column 2, place 2 of 2");
    assert.equal(moveDirectionOf("ArrowLeft"), "left");
    assert.equal(moveDirectionOf("a"), undefined);
  });
});
