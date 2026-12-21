import type { ChartConfiguration } from "chart.js";
import { bool, number, points, seriesOf, text, type GadgetConfig, type Point, type Series } from "./values.js";

/** The colors the built in charts have always used, in order. */
export const PALETTE = ["#5AA454", "#E44D25", "#CFC0BB", "#7aa3e5", "#a8385d", "#aae3f5"] as const;

function color(index: number): string {
  return PALETTE[index % PALETTE.length] ?? PALETTE[0];
}

/** Legend, axes, and animation, read the same way for every chart from the shared chart properties. */
function common(config: GadgetConfig, cartesian: boolean): NonNullable<ChartConfiguration["options"]> {
  const legendTitle = text(config, "chartLegendTitle");
  const options: NonNullable<ChartConfiguration["options"]> = {
    responsive: true,
    maintainAspectRatio: false,
    animation: bool(config, "chartAnimations", true) ? {} : false,
    plugins: {
      legend: {
        display: bool(config, "chartLegend"),
        title: { display: legendTitle !== "", text: legendTitle },
      },
    },
  };
  if (cartesian) {
    options.scales = {
      x: {
        display: bool(config, "chartShowXAxis", true),
        title: { display: bool(config, "chartShowXAxisLabel"), text: text(config, "chartXAxisLabel") },
      },
      y: {
        display: bool(config, "chartShowYAxis", true),
        title: { display: bool(config, "chartShowYAxisLabel"), text: text(config, "chartYAxisLabel") },
        beginAtZero: true,
      },
    };
  }
  return options;
}

/** A vertical bar chart, tallest first, one color per bar. */
export function barChart(config: GadgetConfig, data: readonly Point[]): ChartConfiguration<"bar"> {
  const sorted = [...data].sort((a, b) => b.value - a.value);
  return {
    type: "bar",
    data: {
      labels: sorted.map((point) => point.name),
      datasets: [
        {
          label: text(config, "title", "Value"),
          data: sorted.map((point) => point.value),
          backgroundColor: sorted.map((_, index) => color(index)),
          borderRadius: bool(config, "chartRoundEdges", true) ? 4 : 0,
        },
      ],
    },
    options: common(config, true) as ChartConfiguration<"bar">["options"],
  };
}

/** A line chart, or an area chart with `area`, one line per series over the union of their categories. */
export function lineChart(config: GadgetConfig, series: readonly Series[], area = false): ChartConfiguration<"line"> {
  const labels = [...new Set(series.flatMap((line) => line.series.map((point) => point.name)))];
  return {
    type: "line",
    data: {
      labels,
      datasets: series.map((line, index) => {
        const byName = new Map(line.series.map((point) => [point.name, point.value]));
        return {
          label: line.name,
          data: labels.map((label) => byName.get(label) ?? null),
          borderColor: color(index),
          backgroundColor: area ? `${color(index)}55` : color(index),
          fill: area,
          tension: 0.25,
          spanGaps: true,
        };
      }),
    },
    options: common(config, true) as ChartConfiguration<"line">["options"],
  };
}

/** A pie chart, or a doughnut with `chartDoughnut`. */
export function pieChart(config: GadgetConfig, data: readonly Point[]): ChartConfiguration<"pie" | "doughnut"> {
  return {
    type: bool(config, "chartDoughnut") ? "doughnut" : "pie",
    data: {
      labels: data.map((point) => point.name),
      datasets: [{ data: data.map((point) => point.value), backgroundColor: data.map((_, index) => color(index)) }],
    },
    options: common(config, false) as ChartConfiguration<"pie">["options"],
  };
}

/** One bubble series: `{ name, series: [{ name, x, y, r }] }`. */
export interface BubbleSeries {
  readonly name: string;
  readonly series: readonly { name: string; x: number; y: number; r: number }[];
}

/** Bubble series from data, skipping entries without numeric x, y, and r. */
export function bubbles(value: unknown): BubbleSeries[] {
  if (!Array.isArray(value)) return [];
  return value
    .filter((entry): entry is { name: unknown; series: unknown[] } => !!entry && typeof entry === "object" && Array.isArray((entry as { series?: unknown }).series))
    .map((entry) => ({
      name: String(entry.name),
      series: entry.series
        .map((point) => point as { name?: unknown; x?: unknown; y?: unknown; r?: unknown })
        .filter((point) => [point.x, point.y, point.r].every((v) => Number.isFinite(Number(v))))
        .map((point) => ({ name: String(point.name ?? ""), x: Number(point.x), y: Number(point.y), r: Number(point.r) })),
    }));
}

/** A bubble chart; radii are scaled between `chartMinRadius` and `chartMaxRadius`. */
export function bubbleChart(config: GadgetConfig, data: readonly BubbleSeries[]): ChartConfiguration<"bubble"> {
  const radii = data.flatMap((group) => group.series.map((point) => point.r));
  const smallest = Math.min(...radii);
  const largest = Math.max(...radii);
  const min = number(config, "chartMinRadius", 3);
  const max = number(config, "chartMaxRadius", 20);
  const scale = (r: number): number => (largest === smallest ? (min + max) / 2 : min + ((r - smallest) / (largest - smallest)) * (max - min));
  return {
    type: "bubble",
    data: {
      datasets: data.map((group, index) => ({
        label: group.name,
        data: group.series.map((point) => ({ x: point.x, y: point.y, r: scale(point.r) })),
        backgroundColor: `${color(index)}aa`,
        borderColor: color(index),
      })),
    },
    options: common(config, true) as ChartConfiguration<"bubble">["options"],
  };
}

export { points, seriesOf };
