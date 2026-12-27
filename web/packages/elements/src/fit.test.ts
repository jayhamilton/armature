import { test } from "node:test";
import assert from "node:assert/strict";
import { describeAnswer, gadgetsThatDraw, misfit } from "./fit.js";

test("a gadget without a data source has nothing to complain about", () => {
  assert.equal(misfit("points", undefined), undefined);
});

test("an answer is matched to the gadgets that can draw it", () => {
  assert.deepEqual(gadgetsThatDraw([{ name: "Open", value: 3 }]), ["Bar Chart", "Line Chart", "Area Chart", "Pie Chart", "Number Card", "Table"]);
  assert.deepEqual(gadgetsThatDraw([{ month: "Jan", sales: 10 }]), ["Table"]);
  assert.deepEqual(gadgetsThatDraw({ value: 42 }), ["Statistic"]);
  assert.deepEqual(gadgetsThatDraw(42), ["Statistic"]);
  assert.deepEqual(gadgetsThatDraw([{ name: "North", series: [{ name: "Q1", x: 1, y: 2, r: 3 }] }]), ["Bubble Chart", "Table"]);
});

test("an answer that does not fit says what the gadget draws, and an empty one says so", () => {
  const issues = { total: 2, issues: [{ key: "A-1" }] };
  assert.deepEqual(gadgetsThatDraw(issues), []);
  assert.match(misfit("points", issues)!, /does not fit this gadget, which draws a list of rows with a name and a value/);
  assert.match(misfit("statistic", issues)!, /which draws one value/);
  assert.match(misfit("statistic", null)!, /does not fit/);
  assert.equal(misfit("rows", []), "The data source has no rows now.");
  assert.match(describeAnswer(issues), /^No gadget can draw this as it is/);
  assert.equal(describeAnswer([{ month: "Jan" }]), "Can be drawn as it is by: Table.");
  assert.match(describeAnswer([]), /no rows now/);
});
