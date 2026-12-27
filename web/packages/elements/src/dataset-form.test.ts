import { test } from "node:test";
import assert from "node:assert/strict";
import { choiceOf, choose, describeReading, fieldsOf, firstChoice, kindsFor, listsIn, readingOf, shapeAsIs, toggle, valuesIn, type DatasetReading } from "./dataset-form.js";

/** The way Jira answers a search. */
const JIRA = {
  total: 2,
  issues: [
    { id: "10001", key: "A-1", fields: { status: { name: "Open" }, points: 3, assignee: null, labels: ["ui", "bug"] } },
    { id: "10002", key: "A-2", fields: { status: { name: "Done" }, points: "5", assignee: { "display/name": "Ann" }, labels: [] } },
  ],
};

test("lists are found wherever they are, the outermost first", () => {
  assert.deepEqual(listsIn(JIRA), [{ pointer: "/issues", label: "issues" }]);
  assert.deepEqual(listsIn([{ a: 1 }]), [{ pointer: "", label: "The whole answer" }]);
  assert.deepEqual(listsIn({ data: { deep: { rows: [{ a: 1 }] } }, tags: ["x"], top: [{ b: 1 }] }).map((list) => list.pointer), ["/top", "/data/deep/rows"]);
  assert.deepEqual(listsIn({ total: 3 }), []);
});

test("fields are found in every row, with what is inside them, and say whether they are numbers", () => {
  const fields = fieldsOf(JIRA, "/issues");
  assert.deepEqual(fields.map((field) => field.label), ["id", "key", "fields › status › name", "fields › points", "fields › labels › 1", "fields › assignee › display/name"]);
  assert.deepEqual(fields.filter((field) => field.numeric).map((field) => field.pointer), ["/id", "/fields/points"]);
  assert.equal(fields.at(-1)?.pointer, "/fields/assignee/display~1name");
  assert.equal(fields[2]?.sample, "Open");
});

test("a field that is empty in every row can still be picked, and is not a number", () => {
  assert.deepEqual(fieldsOf([{ due: null }], ""), [{ pointer: "/due", label: "due", numeric: false, sample: "" }]);
});

test("single values are those outside the lists", () => {
  assert.deepEqual(valuesIn(JIRA).map((field) => field.pointer), ["/total"]);
  assert.deepEqual(valuesIn(42).map((field) => field.pointer), [""]);
  assert.deepEqual(valuesIn([1]), []);
});

test("the ways to show an answer are those it has", () => {
  assert.deepEqual(kindsFor(JIRA, "/issues").map(({ kind }) => kind), ["rows", "values", "count-by", "sum-by", "count", "sum", "value"]);
  assert.deepEqual(kindsFor({ total: 3 }, undefined).map(({ kind }) => kind), ["value"]);
  assert.deepEqual(kindsFor({ message: [] }, undefined), []);
  assert.equal(shapeAsIs([{ name: "Open", value: 3 }], ""), "points");
  assert.equal(shapeAsIs([{ name: "Usage", series: [{ name: "Mon", value: 3 }] }], ""), "series");
  assert.equal(shapeAsIs([{ name: "North", series: [{ name: "Q1", x: 1, y: 2, r: 3 }] }], ""), "bubbles");
  assert.equal(shapeAsIs(JIRA, "/issues"), undefined);
});

test("something sensible is picked first, and an id is not what to add up", () => {
  const first = firstChoice(JIRA);
  assert.equal(first.kind, "rows");
  assert.deepEqual(readingOf(first).columns.map((column) => column.name), ["id", "key", "name", "points", "fields › labels › 1", "display/name"]);
  const total = readingOf(choose(JIRA, { ...first, kind: "sum-by", by: "/fields/status/name" }));
  assert.deepEqual(total, { select: "/issues", columns: [], summarize: { measure: "sum", of: "/fields/points", by: "/fields/status/name" }, shape: "points" });
});

test("picking a field keeps the answer's order and the titles a person typed", () => {
  const fields = fieldsOf(JIRA, "/issues");
  const typed = { ...firstChoice(JIRA), fields: [{ name: "Status", from: "/fields/status/name" }] };
  assert.deepEqual(toggle(fields, typed, "/key").fields, [{ name: "key", from: "/key" }, { name: "Status", from: "/fields/status/name" }]);
  assert.deepEqual(toggle(fields, typed, "/fields/status/name").fields, []);
  const same = [{ a: { name: 1 }, b: { name: 2 } }];
  assert.deepEqual(firstChoice(same).fields.map((field) => field.name), ["name", "b › name"]);
});

test("every kind of definition can be edited again, and is described", () => {
  const definitions: [DatasetReading, string][] = [
    [{ select: "/issues", columns: [{ name: "Key", from: "/key" }], summarize: null, shape: "rows" }, "Rows: Key"],
    [{ select: "/issues", columns: [], summarize: null, shape: "rows" }, "Rows, with every field"],
    [{ select: "", columns: [{ name: "name", from: "/key" }, { name: "value", from: "/n" }], summarize: null, shape: "points" }, "A name and a number from each row"],
    [{ select: "/issues", columns: [], summarize: { measure: "count", of: null, by: "/fields/status/name" }, shape: "points" }, "How many rows of each fields › status › name"],
    [{ select: "/issues", columns: [], summarize: { measure: "sum", of: "/n", by: "/s" }, shape: "points" }, "Total n for each s"],
    [{ select: "/issues", columns: [], summarize: { measure: "count", of: null, by: null }, shape: "statistic" }, "How many rows there are"],
    [{ select: "/issues", columns: [], summarize: { measure: "sum", of: "/n", by: null }, shape: "statistic" }, "Total n"],
    [{ select: "/total", columns: [], summarize: null, shape: "statistic" }, "One value"],
    [{ select: "/lines", columns: [], summarize: null, shape: "series" }, "As the service sends it"],
  ];
  for (const [definition, words] of definitions) {
    assert.deepEqual(readingOf(choiceOf(definition)), definition);
    assert.equal(describeReading(definition), words);
  }
});
