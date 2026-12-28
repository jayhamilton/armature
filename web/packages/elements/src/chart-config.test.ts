import { test } from "node:test";
import assert from "node:assert/strict";
import { barChart, bubbleChart, bubbles, categoriesOf, lineChart, pieChart, PALETTE, showsTimeline, timelineWindow, TIMELINE_MIN_CATEGORIES } from "./chart-config.js";

test("a bar chart sorts tallest first, in one color without a legend, and reads axis properties", () => {
  const chart = barChart(
    { title: "Charges", chartLegend: "true", chartShowXAxis: false, chartShowYAxisLabel: true, chartYAxisLabel: "USD" },
    [
      { name: "Traffic", value: 35 },
      { name: "Hosting", value: 120 },
    ],
  );
  assert.deepEqual(chart.data.labels, ["Hosting", "Traffic"]);
  assert.deepEqual(chart.data.datasets[0]?.data, [120, 35]);
  assert.deepEqual(chart.data.datasets[0]?.backgroundColor, PALETTE[0]);
  assert.equal(chart.options?.plugins?.legend?.display, false);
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

test("labels that came with the gadget are not drawn, and several lines have a legend", () => {
  const lines = [{ name: "A", series: [{ name: "Mon", value: 1 }] }, { name: "B", series: [{ name: "Mon", value: 2 }] }];
  const chart = lineChart({ chartLegend: true, chartLegendTitle: "Legend", chartShowYAxisLabel: true, chartYAxisLabel: "Value" }, lines);
  assert.equal(chart.options?.plugins?.legend?.display, true);
  assert.equal(chart.options?.plugins?.legend?.title?.display, false);
  assert.equal((chart.options?.scales as Record<string, { title?: { display?: boolean } }>)["y"]?.title?.display, false);
  assert.equal(chart.data.datasets[0]?.fill, false);
  assert.equal(lineChart({}, lines.slice(0, 1)).data.datasets[0]?.fill, true);
});

test("no two slices look the same past the last color", () => {
  const slices = Array.from({ length: 15 }, (_, index) => ({ name: String(index), value: 1 }));
  assert.equal(new Set(pieChart({}, slices).data.datasets[0]?.backgroundColor as string[]).size, 15);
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
  assert.equal(chart.data.datasets[0]?.backgroundColor, `${PALETTE[0]}99`);
});

test("Show Timeline needs enough categories, and cuts every series to the chosen ones", () => {
  const days = Array.from({ length: 10 }, (_, index) => `Dec ${index + 1}`);
  const series = [
    { name: "Visits", series: days.map((name, value) => ({ name, value })) },
    { name: "Orders", series: days.slice(4).map((name, value) => ({ name, value })) },
  ];
  assert.deepEqual(categoriesOf(series), days);
  assert.equal(showsTimeline({}, series), true);
  assert.equal(showsTimeline({ chartTimeline: false }, series), false);
  assert.equal(showsTimeline({}, [{ name: "Few", series: days.slice(0, TIMELINE_MIN_CATEGORIES - 1).map((name) => ({ name, value: 1 })) }]), false);

  const cut = timelineWindow(series, 3, 5);
  assert.deepEqual(cut[0]?.series.map((point) => point.name), ["Dec 4", "Dec 5", "Dec 6"]);
  assert.deepEqual(cut[1]?.series.map((point) => point.name), ["Dec 5", "Dec 6"]);
  assert.deepEqual(lineChart({}, cut).data.labels, ["Dec 4", "Dec 5", "Dec 6"]);
});

test("Gradient Fill fades bars and pie slices, and an area's fill is a flat tint without it", () => {
  const values = [{ name: "a", value: 1 }, { name: "b", value: 2 }];
  assert.equal(typeof barChart({ chartGradient: true }, values).data.datasets[0]?.backgroundColor, "function");
  assert.equal(barChart({ chartGradient: false }, values).data.datasets[0]?.backgroundColor, PALETTE[0]);

  assert.equal(typeof pieChart({ chartGradient: "true" }, values).data.datasets[0]?.backgroundColor, "function");
  assert.ok(Array.isArray(pieChart({}, values).data.datasets[0]?.backgroundColor));

  const line = [{ name: "A", series: [{ name: "Mon", value: 1 }, { name: "Tue", value: 2 }] }];
  assert.equal(typeof lineChart({ chartGradient: true }, line, true).data.datasets[0]?.backgroundColor, "function");
  assert.equal(lineChart({ chartGradient: false }, line, true).data.datasets[0]?.backgroundColor, `${PALETTE[0]}30`);
  // A line chart has no such setting: a single line keeps its wash.
  assert.equal(typeof lineChart({}, line).data.datasets[0]?.backgroundColor, "function");
});

test("a gradient is drawn across the chart's own area", () => {
  const stops: [number, string][] = [];
  const ctx = {
    createLinearGradient: () => ({ addColorStop: (at: number, c: string) => stops.push([at, c]) }),
    createRadialGradient: () => ({ addColorStop: (at: number, c: string) => stops.push([at, c]) }),
  } as unknown as CanvasRenderingContext2D;
  const chart = { ctx, chartArea: { left: 0, right: 100, top: 0, bottom: 100 } };
  const bar = barChart({ chartGradient: true }, [{ name: "a", value: 1 }]).data.datasets[0]?.backgroundColor as (c: unknown) => unknown;
  bar({ chart });
  assert.deepEqual(stops.splice(0), [[0, `${PALETTE[0]}ff`], [1, `${PALETTE[0]}73`]]);
  const pie = pieChart({ chartGradient: true }, [{ name: "a", value: 1 }, { name: "b", value: 1 }]).data.datasets[0]?.backgroundColor as (c: unknown) => unknown;
  pie({ chart, dataIndex: 1 });
  assert.deepEqual(stops.splice(0), [[0, `${PALETTE[1]}66`], [1, `${PALETTE[1]}ff`]]);
});
