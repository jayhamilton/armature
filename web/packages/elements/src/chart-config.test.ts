import { test } from "node:test";
import assert from "node:assert/strict";
import { barChart, bubbleChart, bubbles, lineChart, pieChart, PALETTE } from "./chart-config.js";

test("a bar chart sorts tallest first and reads axis and legend properties", () => {
  const chart = barChart(
    { title: "Charges", chartLegend: "true", chartShowXAxis: false, chartShowYAxisLabel: true, chartYAxisLabel: "USD" },
    [
      { name: "Traffic", value: 35 },
      { name: "Hosting", value: 120 },
    ],
  );
  assert.deepEqual(chart.data.labels, ["Hosting", "Traffic"]);
  assert.deepEqual(chart.data.datasets[0]?.data, [120, 35]);
  assert.deepEqual(chart.data.datasets[0]?.backgroundColor, [PALETTE[0], PALETTE[1]]);
  assert.equal(chart.options?.plugins?.legend?.display, true);
  const scales = chart.options?.scales as Record<string, { display?: boolean; title?: { text?: string } }>;
  assert.equal(scales["x"]?.display, false);
  assert.equal(scales["y"]?.title?.text, "USD");
});

test("lines share one set of categories and leave gaps where a series has none", () => {
  const chart = lineChart({}, [
    { name: "A", series: [{ name: "Mon", value: 1 }, { name: "Tue", value: 2 }] },
    { name: "B", series: [{ name: "Tue", value: 5 }] },
  ], true);
  assert.deepEqual(chart.data.labels, ["Mon", "Tue"]);
  assert.deepEqual(chart.data.datasets[1]?.data, [null, 5]);
  assert.equal(chart.data.datasets[0]?.fill, true);
});

test("a pie becomes a doughnut when asked", () => {
  assert.equal(pieChart({ chartDoughnut: "true" }, [{ name: "a", value: 1 }]).type, "doughnut");
  assert.equal(pieChart({}, []).type, "pie");
});

test("bubble radii are scaled between the minimum and maximum radius", () => {
  const data = bubbles([{ name: "S", series: [{ name: "a", x: 1, y: 1, r: 10 }, { name: "b", x: 2, y: 2, r: 30 }, { x: "?" }] }]);
  const chart = bubbleChart({ chartMinRadius: 2, chartMaxRadius: 12 }, data);
  const radii = (chart.data.datasets[0]?.data as { r: number }[]).map((point) => point.r);
  assert.deepEqual(radii, [2, 12]);
});
