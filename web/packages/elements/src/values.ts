/**
 * Reading a gadget's inputs (ADR-0015): `config` is its property values by key, as the hosts keep them;
 * `data` is its data source's value (`GET /gadgetInstance/{id}/data`), used in place of the inline data
 * when present. These functions are pure so they can be tested without a browser.
 */

/** A gadget's property values by key, for example `{ chartLegend: true, title: "Usage" }`. */
export type GadgetConfig = Readonly<Record<string, unknown>>;

/** A true or false property; the forms write `"true"` as often as `true`. */
export function bool(config: GadgetConfig, key: string, fallback = false): boolean {
  const value = config[key];
  if (value === undefined || value === null || value === "") return fallback;
  return value === true || value === "true";
}

/** A text property, or the fallback when it is missing or empty. */
export function text(config: GadgetConfig, key: string, fallback = ""): string {
  const value = config[key];
  return typeof value === "string" && value !== "" ? value : typeof value === "number" ? String(value) : fallback;
}

/** A number property, or the fallback when it is missing or not a number. */
export function number(config: GadgetConfig, key: string, fallback = 0): number {
  const parsed = Number(config[key]);
  return config[key] !== "" && config[key] !== null && Number.isFinite(parsed) ? parsed : fallback;
}

/**
 * The data to draw: the data source's value when there is one, else the inline property (`chartData`,
 * `tableData`), which the forms may have stored as a JSON string.
 */
export function source(data: unknown, config: GadgetConfig, key: string): unknown {
  if (data !== undefined) return data;
  const inline = config[key];
  if (typeof inline === "string") {
    try {
      return JSON.parse(inline) as unknown;
    } catch {
      return undefined;
    }
  }
  return inline;
}

/** One value of a chart: a category or date, and its number. */
export interface Point {
  readonly name: string;
  readonly value: number;
}

/** A named line of points, as multi series charts take them. */
export interface Series {
  readonly name: string;
  readonly series: readonly Point[];
}

/** Rows of `{ name, value }`; anything else is skipped, and numbers in strings are read as numbers. */
export function points(value: unknown): Point[] {
  if (!Array.isArray(value)) return [];
  const result: Point[] = [];
  for (const row of value) {
    if (row && typeof row === "object" && "name" in row && "value" in row) {
      const parsed = Number((row as { value: unknown }).value);
      if (Number.isFinite(parsed)) result.push({ name: String((row as { name: unknown }).name), value: parsed });
    }
  }
  return result;
}

/**
 * Series from either shape: `[{ name, series: [{ name, value }] }]`, or a flat `[{ name, value }]`,
 * which becomes one series called `fallbackName`. A data source can answer the flat shape with `map`.
 */
export function seriesOf(value: unknown, fallbackName: string): Series[] {
  if (!Array.isArray(value) || value.length === 0) return [];
  const first = value[0] as { series?: unknown } | null;
  if (first && typeof first === "object" && Array.isArray(first.series)) {
    return value
      .filter((entry): entry is { name: unknown; series: unknown } => !!entry && typeof entry === "object" && "series" in entry)
      .map((entry) => ({ name: String(entry.name), series: points(entry.series) }));
  }
  return [{ name: fallbackName, series: points(value) }];
}

/** A statistic: one value, with optional label, change, and caption. */
export interface Statistic {
  readonly value: string;
  readonly label: string;
  readonly change: string;
  readonly caption: string;
}

/**
 * The statistic to show: the data source's `{ value, label?, change?, caption? }` (or a bare value) wins
 * over the properties `statValue`, `statLabel`, `statChange`, `statCaption`. A typed in change is shown only
 * beside a typed in value: beside a live one it would claim something the source never said.
 */
export function statistic(config: GadgetConfig, data: unknown): Statistic {
  const fromData = data !== null && typeof data === "object" && !Array.isArray(data) ? (data as Record<string, unknown>) : {};
  const bare = data !== null && data !== undefined && typeof data !== "object" ? String(data) : undefined;
  const pick = (dataKey: string, configKey: string, fallback: string): string =>
    fromData[dataKey] !== undefined && fromData[dataKey] !== null ? String(fromData[dataKey]) : text(config, configKey, fallback);
  return {
    value: bare ?? pick("value", "statValue", "0"),
    label: pick("label", "statLabel", ""),
    change: data === null || data === undefined ? text(config, "statChange", "") : String(fromData["change"] ?? ""),
    caption: pick("caption", "statCaption", ""),
  };
}

/** Which way a change such as "+12%" or "-3" points. */
export function trend(change: string): "up" | "down" | "flat" {
  const numeric = parseFloat(change.replace(/[^0-9.\-+]/g, ""));
  if (Number.isNaN(numeric) || numeric === 0) return "flat";
  return numeric > 0 ? "up" : "down";
}

/** A table's rows and columns: `tableColumns` when set, else every key of every row, in order. */
export function table(config: GadgetConfig, rows: unknown): { columns: string[]; rows: Record<string, unknown>[] } {
  const list = Array.isArray(rows)
    ? rows.filter((row): row is Record<string, unknown> => !!row && typeof row === "object" && !Array.isArray(row))
    : [];
  const explicit = text(config, "tableColumns")
    .split(",")
    .map((column) => column.trim())
    .filter((column) => column.length > 0);
  const columns = explicit.length > 0 ? explicit : [...new Set(list.flatMap((row) => Object.keys(row)))];
  const max = number(config, "maxRows", 0);
  return { columns, rows: max > 0 ? list.slice(0, max) : list };
}

/** The cell text for a value: empty for missing, JSON for objects. */
export function cell(value: unknown): string {
  if (value === undefined || value === null) return "";
  return typeof value === "object" ? JSON.stringify(value) : String(value);
}

const YOUTUBE_URL = /(?:youtube(?:-nocookie)?\.com\/(?:watch\?v=|embed\/|shorts\/)|youtu\.be\/)([A-Za-z0-9_-]{11})(?:[?&/].*)?$/;
const VIDEO_ID = /^[A-Za-z0-9_-]{11}$/;

/**
 * The embed address for a YouTube URL or id, rebuilt from the 11 character id alone so nothing else of
 * the input reaches the frame; `undefined` when it is not one.
 */
export function youtubeEmbed(input: string, autoplay: boolean): string | undefined {
  const trimmed = input.trim();
  const id = trimmed.match(YOUTUBE_URL)?.[1] ?? (VIDEO_ID.test(trimmed) ? trimmed : undefined);
  return id === undefined ? undefined : `https://www.youtube-nocookie.com/embed/${id}${autoplay ? "?autoplay=1&mute=1" : ""}`;
}

/** Where a built in illustration is served by every host; ids are letters and dashes only. */
export function illustrationSrc(id: string): string | undefined {
  return /^[a-z][a-z-]*$/.test(id) ? `assets/images/illustrations/${id}.svg` : undefined;
}
