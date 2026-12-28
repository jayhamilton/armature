import { test } from "node:test";
import assert from "node:assert/strict";
import { bool, illustrationSrc, points, seriesOf, source, statistic, table, trend, youtubeEmbed } from "./values.js";

test("the data source's value wins over the inline property, which may be a JSON string", () => {
  assert.deepEqual(source([1], { chartData: [2] }, "chartData"), [1]);
  assert.deepEqual(source(undefined, { chartData: "[2]" }, "chartData"), [2]);
  assert.equal(source(undefined, { chartData: "not json" }, "chartData"), undefined);
});

test("checkbox values arrive as booleans or strings", () => {
  assert.equal(bool({ a: "true", b: false, c: "" }, "a"), true);
  assert.equal(bool({ b: false }, "b", true), false);
  assert.equal(bool({ c: "" }, "c", true), true);
});

test("a flat list of name and value becomes one series; a multi series list is kept", () => {
  assert.deepEqual(seriesOf([{ name: "2026-12-08", value: "18.4" }], "Usage"), [
    { name: "Usage", series: [{ name: "2026-12-08", value: 18.4 }] },
  ]);
  assert.deepEqual(seriesOf([{ name: "A", series: [{ name: "x", value: 1 }] }], "Usage")[0]?.name, "A");
  assert.deepEqual(points([{ name: "x", value: "n/a" }, { value: 2 }]), []);
});

test("a statistic takes the data source's value, then the properties", () => {
  assert.deepEqual(statistic({ statLabel: "Hosting", statValue: "1" }, { value: "Slow", caption: "Since 9:12" }), {
    value: "Slow",
    label: "Hosting",
    change: "",
    caption: "Since 9:12",
  });
  assert.equal(statistic({}, 42).value, "42");
  // A typed in change says nothing about a live value: only the source's own is shown beside one.
  const typed = { statValue: "94.2%", statChange: "+2.4%" };
  assert.equal(statistic(typed, undefined).change, "+2.4%");
  assert.equal(statistic(typed, { value: "Slow" }).change, "");
  assert.equal(statistic(typed, 42).change, "");
  assert.equal(statistic(typed, { value: 42, change: "-3" }).change, "-3");
  assert.equal(trend("+12%"), "up");
  assert.equal(trend("-3"), "down");
  assert.equal(trend("n/a"), "flat");
});

test("a table shows the configured columns, or every key of every row", () => {
  assert.deepEqual(table({}, [{ a: 1 }, { b: 2 }]).columns, ["a", "b"]);
  assert.deepEqual(table({ tableColumns: "b, a", maxRows: "1" }, [{ a: 1 }, { b: 2 }]), {
    columns: ["b", "a"],
    rows: [{ a: 1 }],
  });
});

test("only a YouTube id reaches the video frame, and only a plain id names an illustration", () => {
  assert.equal(youtubeEmbed("https://youtu.be/dQw4w9WgXcQ?t=1", false), "https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ");
  assert.equal(youtubeEmbed("javascript:alert(1)", true), undefined);
  assert.equal(illustrationSrc("server-down"), "assets/images/illustrations/server-down.svg");
  assert.equal(illustrationSrc("../secret"), undefined);
});
