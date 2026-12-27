import assert from "node:assert/strict";
import { describe, it } from "node:test";
import { BOARD_GRID_COLUMNS, columnSpans, ROW_LAYOUT_COLUMNS, ROW_LAYOUTS, rowLayoutOf } from "./row-layouts.js";

describe("row layouts", () => {
  it("fill the board's twelve columns exactly", () => {
    for (const layout of ROW_LAYOUTS) {
      assert.equal(layout.spans.reduce((sum, span) => sum + span, 0), BOARD_GRID_COLUMNS, layout.structure);
    }
  });

  it("read the older full width column as one column", () => {
    assert.equal(rowLayoutOf("one_col_full")?.structure, "one_col");
    assert.equal(ROW_LAYOUT_COLUMNS["one_col_full"], 1);
    assert.equal(ROW_LAYOUT_COLUMNS["masonry"], 4);
  });

  it("share the grid out evenly when a row's columns do not match its layout", () => {
    assert.deepEqual(columnSpans("two_col_wide_narrow", 2), [8, 4]);
    assert.deepEqual(columnSpans("two_col_wide_narrow", 3), [4, 4, 4]);
    assert.deepEqual(columnSpans("unknown", 2), [6, 6]);
  });
});
