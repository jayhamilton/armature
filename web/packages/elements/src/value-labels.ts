import type { ChartType, Plugin } from "chart.js";

declare module "chart.js" {
  // eslint-disable-next-line @typescript-eslint/no-unused-vars
  interface PluginOptionsByType<TType extends ChartType> {
    armatureValues?: { display?: boolean; color?: string; font?: string };
  }
}

const compact = new Intl.NumberFormat(undefined, { notation: "compact", maximumFractionDigits: 1 });

/** A number as a chart shows it: in full under 10,000, then short, such as 20K. */
export function shortNumber(value: string | number): string {
  const amount = Number(value);
  return Math.abs(amount) < 10_000 ? amount.toLocaleString() : compact.format(amount);
}

/** Room above the chart for the tallest bar's value, when values are shown. */
export const VALUE_LABEL_ROOM = 20;

/**
 * Show Data Labels (`chartShowDataLabel`): each bar's value written at its end, above a bar that goes up and below one
 * that goes down. A plugin of Armature's own, a few lines long, instead of a data labels package.
 */
export const valueLabels: Plugin = {
  id: "armatureValues",
  afterDatasetsDraw(chart, _args, options) {
    const { display, color, font } = options as { display?: boolean; color?: string; font?: string };
    if (!display) return;
    const { ctx } = chart;
    ctx.save();
    ctx.fillStyle = color ?? "#17191a";
    ctx.font = `600 12px ${font ?? "system-ui, sans-serif"}`;
    ctx.textAlign = "center";
    chart.data.datasets.forEach((dataset, datasetIndex) => {
      const meta = chart.getDatasetMeta(datasetIndex);
      if (meta.hidden) return;
      meta.data.forEach((element, index) => {
        const value = dataset.data[index];
        if (typeof value !== "number") return;
        const { x, y } = element.getProps(["x", "y"], true) as { x: number; y: number };
        ctx.textBaseline = value < 0 ? "top" : "bottom";
        ctx.fillText(shortNumber(value), x, value < 0 ? y + 4 : y - 4);
      });
    });
    ctx.restore();
  },
};
