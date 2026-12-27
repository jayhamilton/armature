import { bubbles } from "./chart-config.js";
import { points, seriesOf } from "./values.js";

/** What a gadget draws: rows of name and value, lines of them, bubbles, any rows, or one value. */
export type DataShape = "points" | "series" | "bubbles" | "rows" | "statistic";

const SHAPES: Readonly<Record<DataShape, { readonly draws: (data: unknown) => boolean; readonly needs: string }>> = {
  points: { draws: (data) => points(data).length > 0, needs: "a list of rows with a name and a value that is a number" },
  series: {
    draws: (data) => seriesOf(data, "").some((line) => line.series.length > 0),
    needs: "a list of rows with a name and a value that is a number",
  },
  bubbles: { draws: (data) => bubbles(data).some((group) => group.series.length > 0), needs: "a list of groups with a name and a series of x, y, and r" },
  rows: { draws: (data) => Array.isArray(data) && data.some((row) => isRecord(row)), needs: "a list of rows" },
  statistic: {
    draws: (data) => (isRecord(data) ? data["value"] !== undefined && data["value"] !== null : data !== null && typeof data !== "object"),
    needs: "one value",
  },
};

/** The gadgets that can draw a data source's answer, with the name the library gives each. */
const GADGETS: readonly (readonly [title: string, shape: DataShape])[] = [
  ["Bar Chart", "points"],
  ["Line Chart", "series"],
  ["Area Chart", "series"],
  ["Pie Chart", "points"],
  ["Bubble Chart", "bubbles"],
  ["Number Card", "points"],
  ["Statistic", "statistic"],
  ["Table", "rows"],
];

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

/**
 * Why a gadget cannot draw what its data source answered, for the person looking at it; `undefined` when it can, or
 * when there is no data source (`data` is `undefined`). A gadget shows this instead of a sample, which would look like
 * the source's data (SPEC-INC-14, 14a).
 */
export function misfit(shape: DataShape, data: unknown): string | undefined {
  if (data === undefined || SHAPES[shape].draws(data)) return undefined;
  if (Array.isArray(data) && data.length === 0) return "The data source has no rows now.";
  return `The data source's answer does not fit this gadget, which draws ${SHAPES[shape].needs}.`;
}

/** The titles of the gadgets that can draw this answer as it is. */
export function gadgetsThatDraw(data: unknown): string[] {
  return GADGETS.filter(([, shape]) => data !== undefined && SHAPES[shape].draws(data)).map(([title]) => title);
}

/** What someone testing an endpoint is told about its answer. */
export function describeAnswer(data: unknown): string {
  const gadgets = gadgetsThatDraw(data);
  if (gadgets.length > 0) return `Can be drawn as it is by: ${gadgets.join(", ")}.`;
  if (Array.isArray(data) && data.length === 0) return "It has no rows now, so it is not known which gadgets can draw it.";
  return "No gadget can draw this as it is. Charts draw a list of rows with a name and a value; a table draws any list of rows.";
}
