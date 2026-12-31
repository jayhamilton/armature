import type { ChartConfiguration } from "chart.js";
import { bool, number, points, seriesOf, text, type GadgetConfig, type Point, type Series } from "./values.js";
import { shortNumber, VALUE_LABEL_ROOM } from "./value-labels.js";

/** The colors of the hosts' light theme (`--app-subject-1` on), used where a page has no Armature look. */
export const PALETTE = ["#1a73e8", "#e2631a", "#9345c4", "#0f9a6c", "#efa80f"] as const;

/** What a chart is drawn with: a canvas cannot read the page's CSS, so `ChartElement` reads it and hands it over. */
export interface ChartLook {
  /** The gadget's own color, for a chart of one thing. */
  readonly subject: string;
  /** The colors that tell several things apart, in their fixed order. */
  readonly palette: readonly string[];
  readonly text: string;
  readonly quiet: string;
  readonly line: string;
  /** The line through what is being read. */
  readonly edge: string;
  readonly surface: string;
  readonly font: string;
}

export const LIGHT: ChartLook = {
  subject: PALETTE[0],
  palette: PALETTE,
  text: "#17191a",
  quiet: "#62686b",
  line: "#e3e4e3",
  edge: "#c3c8ca",
  surface: "#ffffff",
  font: "system-ui, sans-serif",
};

/** Labels the library fills in for a new chart. They say nothing about its data, so they are not drawn. */
const FILLERS = new Set(["Legend", "Category", "Value", "Time", "X", "Y"]);

/** A label a person wrote; empty for one that came with the gadget. */
function written(config: GadgetConfig, key: string): string {
  const label = text(config, key);
  return FILLERS.has(label) ? "" : label;
}

/** A color with this much of it showing; colors are `#rrggbb`, or `#rrggbbaa` when already faded. */
function faded(color: string, opacity: number): string {
  const [, solid, alpha] = /^(#[0-9a-f]{6})([0-9a-f]{2})?$/i.exec(color) ?? [];
  if (!solid) return color;
  return `${solid}${Math.round(opacity * (alpha ? parseInt(alpha, 16) : 255)).toString(16).padStart(2, "0")}`;
}

/** The nth color; past the last one they start again, fainter, so that no two things look the same. */
function color(look: ChartLook, index: number): string {
  const { palette } = look;
  return faded(palette[index % palette.length] ?? look.subject, index < palette.length ? 1 : index < palette.length * 2 ? 0.55 : 0.3);
}

/** A day as a person writes it: 2026-12-01 as "Dec 1"; anything that is not an ISO day, as it is (SPEC-INC-21). */
export function friendlyName(name: string): string {
  const day = /^(\d{4})-(\d{2})-(\d{2})$/.exec(name);
  if (!day) return name;
  const date = new Date(Number(day[1]), Number(day[2]) - 1, Number(day[3]));
  return date.toLocaleDateString("en-US", { month: "short", day: "numeric" });
}

/** A long bar name on two short lines instead of turned on its side (SPEC-INC-21). */
function wrapped(name: string): string | string[] {
  const words = name.split(" ");
  if (name.length <= 12 || words.length < 2) return name;
  const half = Math.ceil(words.length / 2);
  return [words.slice(0, half).join(" "), words.slice(half).join(" ")];
}

/**
 * What a bar chart shows, in a sentence: its leader and its share of the whole (SPEC-INC-21). Shares are put in words
 * only where the words are true: more than half, nearly half, about a third; otherwise the percentage alone. None when
 * there is one bar, or nothing to share (a total of zero or less).
 */
export function barTakeaway(data: readonly Point[]): string | undefined {
  const sorted = [...data].sort((a, b) => b.value - a.value);
  const total = sorted.reduce((sum, point) => sum + Math.max(0, point.value), 0);
  const top = sorted[0];
  if (!top || total <= 0 || sorted.length < 2) return undefined;
  const share = Math.round((top.value / total) * 100);
  const words = share > 50 ? "more than half" : share === 50 ? "half" : share >= 45 ? "nearly half" : share >= 30 && share <= 36 ? "about a third" : "";
  return words ? `${friendlyName(top.name)} is ${words} of the total, at ${share}%.` : `${friendlyName(top.name)} is ${share}% of the total.`;
}

/**
 * What a single line shows, in a sentence: its high point against a typical one, the median (SPEC-INC-21), and the note
 * the chart writes on that point. None for several lines, or fewer than three points.
 */
export function lineTakeaway(series: readonly Series[]): { text: string; index: number; note: string } | undefined {
  if (series.length !== 1) return undefined;
  const line = series[0]!.series;
  if (line.length < 3) return undefined;
  let peak = 0;
  line.forEach((point, index) => {
    if (point.value > line[peak]!.value) peak = index;
  });
  const sorted = line.map((point) => point.value).sort((a, b) => a - b);
  const typical = sorted[Math.floor(sorted.length / 2)]!;
  const high = line[peak]!;
  const days = /^\d{4}-\d{2}-\d{2}$/.test(high.name);
  // Compared only when the high point stands well clear of a typical one: twice or more.
  const ratio = typical > 0 ? high.value / typical : 0;
  const compared = ratio >= 2 ? `, about ${Math.round(ratio)} times a typical ${days ? "day" : "point"}` : "";
  return {
    text: `${friendlyName(high.name)} was the high point, at ${shortNumber(high.value)}${compared}.`,
    index: peak,
    note: `${shortNumber(high.value)} on ${friendlyName(high.name)}`,
  };
}

/** An axis number: in full under 10,000, then short, such as 20K. */
const tick = shortNumber;

/** Legend, axes, and animation, read the same way for every chart from the shared chart properties. */
function common(config: GadgetConfig, look: ChartLook, kind: "category" | "numbers" | "none", several: boolean): NonNullable<ChartConfiguration["options"]> {
  const legendTitle = written(config, "chartLegendTitle");
  const font = { family: look.font, size: 12.5 };
  const options: NonNullable<ChartConfiguration["options"]> = {
    responsive: true,
    maintainAspectRatio: false,
    color: look.quiet,
    font,
    animation: bool(config, "chartAnimations", true) ? { duration: 700, easing: "easeOutQuart" } : false,
    plugins: {
      // One thing needs no legend: the gadget's title says what it is.
      legend: {
        display: several && bool(config, "chartLegend"),
        position: kind === "none" ? "right" : "top",
        align: kind === "none" ? "center" : "end",
        title: { display: legendTitle !== "", text: legendTitle, color: look.quiet, font },
        labels: { color: look.text, font, usePointStyle: true, pointStyle: "rectRounded", boxWidth: 9, boxHeight: 9, padding: 14 },
      },
      armatureReading: { color: look.edge },
      tooltip: {
        backgroundColor: look.surface,
        titleColor: look.quiet,
        bodyColor: look.text,
        borderColor: look.line,
        borderWidth: 1,
        cornerRadius: 8,
        padding: 10,
        titleFont: { ...font, weight: "normal" },
        bodyFont: { ...font, weight: "bold" },
        usePointStyle: true,
        boxPadding: 5,
      },
    },
  };
  if (kind !== "none") {
    const title = (show: string, key: string) => {
      const label = written(config, key);
      return { display: bool(config, show) && label !== "", text: label, color: look.quiet, font };
    };
    options.scales = {
      x: {
        display: bool(config, "chartShowXAxis", true),
        title: title("chartShowXAxisLabel", "chartXAxisLabel"),
        grid: { display: false },
        border: { display: false },
        ticks: {
          color: look.quiet,
          font,
          maxRotation: 0,
          autoSkipPadding: 14,
          ...(kind === "numbers"
            ? { callback: tick }
            : {
                callback(this: { getLabelForValue(value: number): unknown }, value: string | number) {
                  const label = this.getLabelForValue(Number(value));
                  return typeof label === "string" ? friendlyName(label) : (label as string[]);
                },
              }),
        },
      },
      y: {
        display: bool(config, "chartShowYAxis", true),
        title: title("chartShowYAxisLabel", "chartYAxisLabel"),
        beginAtZero: true,
        grid: { color: look.line, drawTicks: false },
        border: { display: false },
        ticks: { color: look.quiet, font, padding: 8, maxTicksLimit: 5, callback: tick },
      },
    };
  }
  return options;
}

/** A vertical bar chart, tallest first, in the gadget's color: the names under the bars tell them apart. */
export function barChart(config: GadgetConfig, data: readonly Point[], look: ChartLook = LIGHT): ChartConfiguration<"bar"> {
  const sorted = [...data].sort((a, b) => b.value - a.value);
  const options = common(config, look, "category", false) as NonNullable<ChartConfiguration<"bar">["options"]>;
  // Only its name says which bar is which, so names turn rather than some being left out, as days under a line are.
  const names = options.scales?.["x"]?.ticks;
  if (names) Object.assign(names, { maxRotation: 0, autoSkip: sorted.length > 12 });
  const showValues = bool(config, "chartShowDataLabel");
  options.plugins = { ...options.plugins, armatureValues: { display: showValues, color: look.text, font: look.font } };
  if (showValues) {
    options.layout = { padding: { top: VALUE_LABEL_ROOM } };
    // The values are written on the bars, so the scale at the side only repeats them (SPEC-INC-21).
    const side = options.scales?.["y"];
    if (side) Object.assign(side, { display: false });
  }
  // Say what the chart shows: the leader in the gadget's color, the rest a quiet gray, so the eye goes to the finding.
  const leader = bool(config, "chartFinding", true) && sorted.length > 1;
  const quiet = faded(look.quiet, 0.35);
  return {
    type: "bar",
    data: {
      labels: sorted.map((point) => wrapped(point.name)),
      datasets: [
        {
          label: text(config, "title", "Value"),
          data: sorted.map((point) => point.value),
          // With Gradient Fill the colored bar fades toward its foot; the quiet ones stay flat.
          backgroundColor: leader
            ? (context: { dataIndex: number; chart: { ctx: CanvasRenderingContext2D; chartArea?: { top: number; bottom: number } } }) =>
                context.dataIndex > 0 ? quiet : bool(config, "chartGradient") ? fade(look.subject, 1, 0.45)(context) : look.subject
            : bool(config, "chartGradient")
              ? fade(look.subject, 1, 0.45)
              : look.subject,
          hoverBackgroundColor: leader
            ? sorted.map((_, index) => (index === 0 ? faded(look.subject, 0.8) : faded(look.quiet, 0.5)))
            : faded(look.subject, 0.8),
          borderRadius: bool(config, "chartRoundEdges") ? 12 : 6,
          maxBarThickness: 44,
          categoryPercentage: 0.75,
        },
      ],
    },
    options,
  };
}

/** A color from the top of the chart down to almost nothing at its foot. */
function wash(hue: string, strength: number) {
  return ({ chart }: { chart: { ctx: CanvasRenderingContext2D; chartArea?: { top: number; bottom: number } } }) => {
    if (!chart.chartArea) return faded(hue, strength / 2);
    const gradient = chart.ctx.createLinearGradient(0, chart.chartArea.top, 0, chart.chartArea.bottom);
    gradient.addColorStop(0, faded(hue, strength));
    gradient.addColorStop(1, faded(hue, 0.03));
    return gradient;
  };
}

/** For Gradient Fill on a bar chart: the color at full strength at the top of the chart, fading toward its foot. */
function fade(hue: string, top: number, foot: number) {
  return ({ chart }: { chart: { ctx: CanvasRenderingContext2D; chartArea?: { top: number; bottom: number } } }) => {
    if (!chart.chartArea) return hue;
    const gradient = chart.ctx.createLinearGradient(0, chart.chartArea.top, 0, chart.chartArea.bottom);
    gradient.addColorStop(0, faded(hue, top));
    gradient.addColorStop(1, faded(hue, foot));
    return gradient;
  };
}

/** For Gradient Fill on a pie: each slice paler at the middle and full at the edge. */
function radial(hues: readonly string[]) {
  return ({ chart, dataIndex }: { chart: { ctx: CanvasRenderingContext2D; chartArea?: { left: number; right: number; top: number; bottom: number } }; dataIndex: number }) => {
    const hue = hues[dataIndex] ?? hues[0] ?? "#000000";
    const area = chart.chartArea;
    if (!area) return hue;
    const x = (area.left + area.right) / 2;
    const y = (area.top + area.bottom) / 2;
    const radius = Math.max(1, Math.min(area.right - area.left, area.bottom - area.top) / 2);
    const gradient = chart.ctx.createRadialGradient(x, y, 0, x, y, radius);
    gradient.addColorStop(0, faded(hue, 0.4));
    gradient.addColorStop(1, hue);
    return gradient;
  };
}

/**
 * A line chart, or an area chart with `area`, one line per series over the union of their categories. A single line is
 * filled under it as well; several are only when they are areas, and more faintly, since they lie over each other.
 * An area chart's fill fades toward the foot with Gradient Fill (`chartGradient`), and is one flat tint without it.
 */
export function lineChart(config: GadgetConfig, series: readonly Series[], area = false, look: ChartLook = LIGHT): ChartConfiguration<"line"> {
  const labels = [...new Set(series.flatMap((line) => line.series.map((point) => point.name)))];
  const several = series.length > 1;
  const options = common(config, look, "category", several) as NonNullable<ChartConfiguration<"line">["options"]>;
  // Say what the chart shows: one line gets a note on its high point.
  const finding = bool(config, "chartFinding", true) ? lineTakeaway(series) : undefined;
  if (finding) {
    options.plugins = { ...options.plugins, armatureNote: { index: labels.indexOf(series[0]!.series[finding.index]!.name), text: finding.note, color: look.text, font: look.font } };
    options.layout = { padding: { top: 22 } };
  }
  return {
    type: "line",
    data: {
      labels,
      datasets: series.map((line, index) => {
        const byName = new Map(line.series.map((point) => [point.name, point.value]));
        const hue = several ? color(look, index) : look.subject;
        const strength = several ? 0.2 : 0.38;
        const flat = area && !bool(config, "chartGradient");
        return {
          label: line.name,
          data: labels.map((label) => byName.get(label) ?? null),
          borderColor: hue,
          backgroundColor: flat ? faded(hue, strength / 2) : wash(hue, strength),
          fill: area || !several,
          borderWidth: 2.25,
          borderJoinStyle: "round" as const,
          borderCapStyle: "round" as const,
          // A line of one point would show nothing.
          pointRadius: labels.length === 1 ? 4.5 : 0,
          pointHitRadius: 12,
          pointHoverRadius: 4.5,
          pointBackgroundColor: hue,
          pointHoverBackgroundColor: hue,
          pointHoverBorderColor: look.surface,
          pointHoverBorderWidth: 2,
          spanGaps: true,
        };
      }),
    },
    options: { ...options, interaction: { mode: "index", intersect: false } },
  };
}

/** The categories of some series, in the order a line chart lays them out. */
export function categoriesOf(series: readonly Series[]): string[] {
  return [...new Set(series.flatMap((line) => line.series.map((point) => point.name)))];
}

/** Fewer categories than this need no timeline: they all fit. */
export const TIMELINE_MIN_CATEGORIES = 8;

/** Whether a line or area chart shows its timeline: Show Timeline (`chartTimeline`, on unless turned off), with enough to choose from. */
export function showsTimeline(config: GadgetConfig, series: readonly Series[]): boolean {
  return bool(config, "chartTimeline", true) && categoriesOf(series).length >= TIMELINE_MIN_CATEGORIES;
}

/** The series cut to the categories from `from` to `to` (indexes into `categoriesOf`, both kept), for the timeline. */
export function timelineWindow(series: readonly Series[], from: number, to: number): Series[] {
  const kept = new Set(categoriesOf(series).slice(Math.max(0, from), Math.max(from, to) + 1));
  return series.map((line) => ({ ...line, series: line.series.filter((point) => kept.has(point.name)) }));
}

/** A pie chart, or a doughnut with `chartDoughnut`. */
export function pieChart(config: GadgetConfig, data: readonly Point[], look: ChartLook = LIGHT): ChartConfiguration<"pie" | "doughnut"> {
  const doughnut = bool(config, "chartDoughnut");
  const hues = data.map((_, index) => color(look, index));
  return {
    type: doughnut ? "doughnut" : "pie",
    data: {
      labels: data.map((point) => point.name),
      datasets: [
        {
          data: data.map((point) => point.value),
          backgroundColor: bool(config, "chartGradient") ? radial(hues) : hues,
          borderColor: look.surface,
          borderWidth: 2,
          ...(doughnut ? { cutout: "66%" } : {}),
        },
      ],
    },
    options: common(config, look, "none", true) as ChartConfiguration<"pie">["options"],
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
export function bubbleChart(config: GadgetConfig, data: readonly BubbleSeries[], look: ChartLook = LIGHT): ChartConfiguration<"bubble"> {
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
        backgroundColor: faded(color(look, index), 0.6),
        borderColor: color(look, index),
      })),
    },
    options: common(config, look, "numbers", data.length > 1) as ChartConfiguration<"bubble">["options"],
  };
}

export { points, seriesOf };
