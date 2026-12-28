import assert from "node:assert/strict";
import { describe, it } from "node:test";

import { whatChanged, type ComparableBoard } from "./what-changed.js";

/** One row of columns, each gadget an id and what it says. */
const board = (id: number, ...columns: [number, string][][]): ComparableBoard => ({
  id,
  rows: [{ columns: columns.map((gadgets) => ({ gadgets: gadgets.map(([instanceId, title]) => ({ instanceId, title })) })) }],
});

describe("what changed on the board on screen", () => {
  it("is nothing when it was only read again, or when it is another board", () => {
    assert.deepEqual(whatChanged(board(1, [[1, "a"]]), board(1, [[1, "a"]])), { gadgets: [], places: false });
    assert.deepEqual(whatChanged(board(1, [[1, "a"]]), board(2, [[2, "b"]])), { gadgets: [], places: false });
    assert.deepEqual(whatChanged(null, board(1, [[1, "a"]])), { gadgets: [], places: false });
  });

  it("is the gadget that says something else, and not one that only moved", () => {
    assert.deepEqual(whatChanged(board(1, [[1, "a"], [2, "b"]]), board(1, [[1, "a"], [2, "c"]])), { gadgets: [2], places: false });
    assert.deepEqual(whatChanged(board(1, [[1, "a"], [2, "b"]]), board(1, [[1, "a"]], [[2, "b"]])), { gadgets: [], places: true });
  });

  it("is a gadget that came, and the places when one went", () => {
    assert.deepEqual(whatChanged(board(1, [[1, "a"]]), board(1, [[1, "a"], [2, "b"]])), { gadgets: [2], places: true });
    assert.deepEqual(whatChanged(board(1, [[1, "a"], [2, "b"]]), board(1, [[1, "a"]])), { gadgets: [], places: true });
  });
});
