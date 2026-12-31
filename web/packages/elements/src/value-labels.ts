import type { ChartType, Plugin } from "chart.js";

declare module "chart.js" {
  // eslint-disable-next-line @typescript-eslint/no-unused-vars
  interface PluginOptionsByType<TType extends ChartType> {
    armatureValues?: { display?: boolean; color?: string; font?: string };
    armatureNote?: { index?: number; text?: string; color?: string; font?: string };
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

/**
 * Say what the chart shows (`chartFinding`, SPEC-INC-21): a note pointing at one point of the first line, its peak, the way
 * a newspaper's chart writes on itself: a dot on the point, a short line up, and the words beside it.
 */
export const pointNote: Plugin = {
  id: "armatureNote",
  afterDatasetsDraw(chart, _args, options) {
    const { index, text, color, font } = options as { index?: number; text?: string; color?: string; font?: string };
    if (index === undefined || !text) return;
    const point = chart.getDatasetMeta(0).data[index];
    if (!point) return;
    const { x, y } = point.getProps(["x", "y"], true) as { x: number; y: number };
    const { ctx, chartArea } = chart;
    ctx.save();
    ctx.strokeStyle = color ?? "#121212";
    ctx.fillStyle = color ?? "#121212";
    ctx.lineWidth = 1;
    ctx.beginPath();
    ctx.arc(x, y, 4, 0, Math.PI * 2);
    ctx.fill();
    const top = Math.max(chartArea.top + 8, y - 34);
    ctx.beginPath();
    ctx.moveTo(x, y - 6);
    ctx.lineTo(x, top);
    ctx.stroke();
    ctx.font = `600 12.5px ${font ?? "system-ui, sans-serif"}`;
    ctx.textBaseline = "middle";
    const width = ctx.measureText(text).width;
    const right = x + 6 + width <= chartArea.right;
    ctx.textAlign = right ? "left" : "right";
    ctx.fillText(text, right ? x + 6 : x - 6, top + 2);
    ctx.restore();
  },
};
