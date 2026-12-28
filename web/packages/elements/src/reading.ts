import type { Chart, ChartType, Plugin } from "chart.js";

declare module "chart.js" {
  // eslint-disable-next-line @typescript-eslint/no-unused-vars
  interface PluginOptionsByType<TType extends ChartType> {
    armatureReading?: { color?: string };
  }
}

/** What the other charts say when one is pointed at: the name under the pointer and their value for it. */
export interface Reading {
  readonly name: string;
  readonly value: string;
}

/** A chart that shows the name being read, or nothing when it is `undefined` or not one of its own. */
interface Reader {
  read(name: string | undefined, pointedAt: boolean): void;
}

const readers = new Set<Reader>();

export function follow(reader: Reader): () => void {
  readers.add(reader);
  return () => readers.delete(reader);
}

/** One chart is pointed at, at this name; every other chart on the page reads the same one. */
export function readAll(name: string | undefined, pointedAt: Reader): void {
  for (const reader of readers) reader.read(name, reader === pointedAt);
}

/** Marks a name in a chart and says its value there, or its values; `undefined` when the chart does not have it. */
export function mark(chart: Chart, name: string | undefined): string | undefined {
  const index = name === undefined ? -1 : (chart.data.labels ?? []).indexOf(name);
  const values = index < 0 ? [] : chart.data.datasets.map((set) => set.data[index]).map((value) => (typeof value === "number" ? value : undefined));
  chart.setActiveElements(values.flatMap((value, datasetIndex) => (value === undefined ? [] : [{ datasetIndex, index }])));
  chart.draw();
  const read = values.filter((value) => value !== undefined);
  return read.length === 0 ? undefined : read.map((value) => value.toLocaleString()).join(" · ");
}

/** The line through a line chart's marked points, behind them. */
export const readingLine: Plugin = {
  id: "armatureReading",
  beforeDatasetsDraw(chart, _args, options) {
    const [active] = chart.getActiveElements();
    if (!active || (chart.config as { type?: string }).type !== "line") return;
    const { ctx, chartArea } = chart;
    ctx.save();
    ctx.strokeStyle = (options as { color?: string }).color ?? "#c3c8ca";
    ctx.lineWidth = 1;
    ctx.beginPath();
    ctx.moveTo(Math.round(active.element.x) + 0.5, chartArea.top);
    ctx.lineTo(Math.round(active.element.x) + 0.5, chartArea.bottom);
    ctx.stroke();
    ctx.restore();
  },
};

/**
 * Shows in a gadget's header what its chart reads while another chart is pointed at (INC-16c). `header` is inside the
 * card, and `.gadget-reading` inside the header. Returns how to stop.
 */
export function showReadings(header: HTMLElement): () => void {
  const card = header.closest(".gadget-card");
  const show = (event: Event): void => {
    const reading = (event as CustomEvent<Reading | undefined>).detail;
    const place = header.querySelector(".gadget-reading");
    if (!place) return;
    const value = document.createElement("b");
    value.textContent = reading?.value ?? "";
    place.replaceChildren(...(reading ? [`${reading.name} `, value] : []));
  };
  card?.addEventListener("armature-reading", show);
  return () => card?.removeEventListener("armature-reading", show);
}
