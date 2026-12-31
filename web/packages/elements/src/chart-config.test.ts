import { test } from "node:test";
import assert from "node:assert/strict";
import { barChart, barTakeaway, bubbleChart, bubbles, categoriesOf, friendlyName, lineChart, lineTakeaway, pieChart, PALETTE, showsTimeline, timelineWindow, TIMELINE_MIN_CATEGORIES } from "./chart-config.js";

test("a bar chart sorts tallest first, in one color without a legend, and reads axis properties", () => {
  const chart = barChart(
    { title: "Charges", chartLegend: "true", chartShowXAxis: false, chartShowYAxisLabel: true, chartYAxisLabel: "USD", chartFinding: false },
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
  assert.equal(typeof barChart({ chartGradient: true, chartFinding: false }, values).data.datasets[0]?.backgroundColor, "function");
  assert.equal(barChart({ chartGradient: false, chartFinding: false }, values).data.datasets[0]?.backgroundColor, PALETTE[0]);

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

test("a day reads as a person writes it, and other names are left alone", () => {
  assert.equal(friendlyName("2026-12-01"), "Dec 1");
  assert.equal(friendlyName("Website hosting"), "Website hosting");
  assert.equal(friendlyName("2026-12"), "2026-12");
});

test("Say what the chart shows colors the leading bar and quiets the rest", () => {
  const values = [{ name: "Backups", value: 15 }, { name: "Website hosting", value: 120 }, { name: "Content delivery", value: 35 }];
  const color = barChart({}, values).data.datasets[0]?.backgroundColor as (c: unknown) => string;
  const chart = { ctx: {} as CanvasRenderingContext2D };
  assert.equal(color({ dataIndex: 0, chart }), PALETTE[0]);
  assert.notEqual(color({ dataIndex: 1, chart }), PALETTE[0]);
  assert.deepEqual(barChart({}, values).data.labels, [["Website", "hosting"], ["Content", "delivery"], "Backups"]);
  assert.equal(barChart({ chartFinding: false }, values).data.datasets[0]?.backgroundColor, PALETTE[0]);
});

test("values written on the bars take the place of the scale at the side", () => {
  const values = [{ name: "a", value: 1 }, { name: "b", value: 2 }];
  const scales = (config: Record<string, unknown>) => barChart(config, values).options?.scales as Record<string, { display?: boolean }>;
  assert.equal(scales({ chartShowDataLabel: true })["y"]?.display, false);
  assert.notEqual(scales({ chartShowDataLabel: false })["y"]?.display, false);
});

test("a bar chart's sentence names its leader and puts its share in true words", () => {
  assert.equal(barTakeaway([{ name: "Hosting", value: 120 }, { name: "Delivery", value: 35 }, { name: "Backups", value: 15 }]), "Hosting is more than half of the total, at 71%.");
  assert.equal(barTakeaway([{ name: "Hosting", value: 120 }, { name: "Servers", value: 84.5 }, { name: "Delivery", value: 35 }, { name: "Backups", value: 15 }]), "Hosting is nearly half of the total, at 47%.");
  assert.equal(barTakeaway([{ name: "A", value: 34 }, { name: "B", value: 33 }, { name: "C", value: 33 }]), "A is about a third of the total, at 34%.");
  assert.equal(barTakeaway([{ name: "A", value: 25 }, { name: "B", value: 25 }, { name: "C", value: 25 }, { name: "D", value: 25 }]), "A is 25% of the total.");
  assert.equal(barTakeaway([{ name: "Only", value: 5 }]), undefined);
  assert.equal(barTakeaway([{ name: "A", value: 0 }, { name: "B", value: 0 }]), undefined);
});

test("a single line's sentence names its high point against a typical one", () => {
  const days = [1.2, 1.1, 1.3, 1.2, 1.4, 1.1, 1.3, 18.4, 21.7, 1.5].map((value, index) => ({ name: `2026-12-${String(index + 1).padStart(2, "0")}`, value }));
  const finding = lineTakeaway([{ name: "Visitors", series: days }]);
  assert.equal(finding?.text, "Dec 9 was the high point, at 21.7, about 17 times a typical day.");
  assert.equal(finding?.index, 8);
  assert.equal(finding?.note, "21.7 on Dec 9");
  assert.equal(lineTakeaway([{ name: "Flat", series: [{ name: "a", value: 2 }, { name: "b", value: 3 }, { name: "c", value: 2 }] }])?.text, "b was the high point, at 3.");
  assert.equal(lineTakeaway([{ name: "A", series: days }, { name: "B", series: days }]), undefined);
  const chart = lineChart({}, [{ name: "Visitors", series: days }]);
  assert.equal(chart.options?.plugins?.armatureNote?.index, 8);
  assert.equal(lineChart({ chartFinding: false }, [{ name: "Visitors", series: days }]).options?.plugins?.armatureNote, undefined);
});
