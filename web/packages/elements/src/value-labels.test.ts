import { test } from "node:test";
import assert from "node:assert/strict";
import type { Chart } from "chart.js";
import { barChart } from "./chart-config.js";
import { shortNumber, valueLabels, VALUE_LABEL_ROOM } from "./value-labels.js";

test("Show Data Labels turns the bar chart's values on, with room above the tallest bar", () => {
  const values = [{ name: "a", value: 12 }];
  const on = barChart({ chartShowDataLabel: true }, values);
  assert.equal(on.options?.plugins?.armatureValues?.display, true);
  assert.deepEqual(on.options?.layout?.padding, { top: VALUE_LABEL_ROOM });
  const off = barChart({}, values);
  assert.equal(off.options?.plugins?.armatureValues?.display, false);
  assert.equal(off.options?.layout, undefined);
});

test("each bar's value is written at its end, above a bar that rises and below one that falls", () => {
  const written: [string, number, number, string][] = [];
  const ctx = {
    save() {}, restore() {},
    textBaseline: "",
    fillText(this: { textBaseline: string }, text: string, x: number, y: number) { written.push([text, x, y, this.textBaseline]); },
  };
  const bar = (x: number, y: number) => ({ getProps: () => ({ x, y }) });
  const chart = {
    ctx,
    data: { datasets: [{ data: [1200, -3, null] }] },
    getDatasetMeta: () => ({ hidden: false, data: [bar(10, 50), bar(30, 120), bar(50, 80)] }),
  } as unknown as Chart;
  const draw = valueLabels.afterDatasetsDraw as (chart: Chart, args: object, options: object) => void;

  draw(chart, {}, { display: false });
  assert.equal(written.length, 0);
  draw(chart, {}, { display: true });
  assert.deepEqual(written, [[shortNumber(1200), 10, 46, "bottom"], [shortNumber(-3), 30, 124, "top"]]);
});

test("a long number is written short", () => {
  assert.equal(shortNumber(9999), (9999).toLocaleString());
  assert.notEqual(shortNumber(25000), (25000).toLocaleString());
});
