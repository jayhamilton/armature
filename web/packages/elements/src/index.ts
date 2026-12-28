/**
 * `@armature/elements`: the built in gadgets as custom elements (ADR-0015), one implementation rendered
 * unchanged by every host. A host looks up a gadget's `componentType`, loads its element (each in its own
 * chunk), and sets `config` and `data` on it.
 *
 * @packageDocumentation
 */

export type { GadgetConfig, Point, Series, Statistic } from "./values.js";
export { points, seriesOf, statistic, table, trend, youtubeEmbed, illustrationSrc } from "./values.js";
export { barChart, lineChart, pieChart, bubbleChart, bubbles, PALETTE } from "./chart-config.js";

export { describeAnswer, gadgetsForShape, gadgetsThatDraw, misfit, showsShape, type DataShape } from "./fit.js";

export { gadgetLook, type GadgetLook } from "./gadget-look.js";

export { showReadings, type Reading } from "./reading.js";

export { toggleFull, type Move } from "./gadget-full.js";

export { stillGadget } from "./gadget-still.js";

/** A gadget element: its tag, and the module that defines it. */
export interface GadgetElementEntry {
  readonly tag: string;
  readonly load: () => Promise<unknown>;
}

/**
 * The built in gadgets, by the `componentType` the hosts store (SPEC-INC-04, 04d). The text gadget is not
 * here yet: rendering its markdown safely needs a sanitizer the dependency policy does not list.
 */
export const GADGET_ELEMENTS: Readonly<Record<string, GadgetElementEntry>> = {
  BarChartComponent: { tag: "armature-bar-chart", load: () => import("./elements/bar-chart.js") },
  LineChartComponent: { tag: "armature-line-chart", load: () => import("./elements/line-chart.js") },
  AreaChartComponent: { tag: "armature-area-chart", load: () => import("./elements/area-chart.js") },
  PieChartComponent: { tag: "armature-pie-chart", load: () => import("./elements/pie-chart.js") },
  BubbleChartComponent: { tag: "armature-bubble-chart", load: () => import("./elements/bubble-chart.js") },
  NumberCardComponent: { tag: "armature-number-card", load: () => import("./elements/number-card.js") },
  StatisticComponent: { tag: "armature-statistic", load: () => import("./elements/statistic.js") },
  TableComponent: { tag: "armature-table", load: () => import("./elements/table.js") },
  VideoComponent: { tag: "armature-video", load: () => import("./elements/video.js") },
  IllustrationComponent: { tag: "armature-illustration", load: () => import("./elements/illustration.js") },
};

/**
 * Loads (and so defines) `armature-dataset-editor`, the *Datasets* tab of every host's settings (INC-14b); resolves to
 * its tag. A host sets its `datasets` and `endpoints` clients.
 */
export async function defineDatasetEditor(): Promise<string> {
  await import("./dataset-editor.js");
  return "armature-dataset-editor";
}

/**
 * Loads (and so defines) `armature-approved-hosts`, which the *Endpoints* tab of every host shows (INC-14c); resolves to
 * its tag. A host sets its `client`, and the `address` being typed.
 */
export async function defineApprovedHosts(): Promise<string> {
  await import("./approved-hosts.js");
  return "armature-approved-hosts";
}

/** The element for a `componentType`, if one exists. */
export function gadgetElement(componentType: string): GadgetElementEntry | undefined {
  return Object.prototype.hasOwnProperty.call(GADGET_ELEMENTS, componentType) ? GADGET_ELEMENTS[componentType] : undefined;
}

/** Loads (and so defines) the element for a `componentType`; resolves to its tag, or `undefined` if there is none. */
export async function defineGadgetElement(componentType: string): Promise<string | undefined> {
  const entry = gadgetElement(componentType);
  if (!entry) return undefined;
  await entry.load();
  return entry.tag;
}
