import { bubbles } from "./chart-config.js";
import type { DataShape } from "./fit.js";
import { points, seriesOf } from "./values.js";

/**
 * What the dataset editor knows without a screen (INC-14b): which lists and fields a service's answer has, and how
 * what a person picked becomes a dataset's definition and back. People pick from what the service said, so nobody
 * writes a JSON Pointer.
 */

/** The part of a dataset that says what to take from the answer. */
export interface DatasetReading {
  readonly select: string;
  readonly columns: readonly { readonly name: string; readonly from: string }[];
  readonly summarize: { readonly measure: "count" | "sum"; readonly of?: string | null; readonly by?: string | null } | null;
  readonly shape: DataShape;
}

/** What to show. */
export type DatasetKind = "rows" | "values" | "count-by" | "sum-by" | "count" | "sum" | "value" | "as-is";

/** What a person has picked so far. Every field is a JSON Pointer, into the list's rows or (for `single`) the answer. */
export interface DatasetChoice {
  readonly kind: DatasetKind;
  /** The list whose rows are read; `undefined` when the answer has none, or none was picked. */
  readonly list: string | undefined;
  /** For `rows`: the fields to show, in order, with their column titles; none means all of them. */
  readonly fields: readonly { readonly name: string; readonly from: string }[];
  /** For `values`. */
  readonly name: string;
  readonly value: string;
  /** For `count-by` and `sum-by`. */
  readonly by: string;
  /** For `sum` and `sum-by`. */
  readonly of: string;
  /** For `value`: the one value in the answer. */
  readonly single: string;
  /** For `as-is`. */
  readonly shape: DataShape;
}

/** Something in an answer to pick, by its place, with words for that place. */
export interface AnswerPart {
  readonly pointer: string;
  readonly label: string;
}

export interface AnswerField extends AnswerPart {
  /** Whether everything seen there is a number, or a text that is one. */
  readonly numeric: boolean;
  /** One of the values seen, so a person recognizes the field. */
  readonly sample: string;
}

const MAX_DEPTH = 5;
const MAX_FIELDS = 100;
const FIRST_FIELDS = 6;
const MAX_SAMPLE = 40;

type Row = Record<string, unknown>;
const isRow = (value: unknown): value is Row => typeof value === "object" && value !== null && !Array.isArray(value);
const isRows = (value: unknown): value is unknown[] => Array.isArray(value) && value.some(isRow);

/** The lists of rows in an answer, the outermost first. */
export function listsIn(answer: unknown): AnswerPart[] {
  const found: AnswerPart[] = [];
  let level: { value: unknown; path: string[] }[] = [{ value: answer, path: [] }];
  for (let depth = 0; depth < MAX_DEPTH && level.length > 0; depth++) {
    const next: typeof level = [];
    for (const { value, path } of level) {
      if (isRows(value)) found.push({ pointer: pointerTo(path), label: path.length === 0 ? "The whole answer" : labelOf(path) });
      else if (isRow(value)) for (const [key, member] of Object.entries(value)) next.push({ value: member, path: [...path, key] });
    }
    level = next;
  }
  return found;
}

/** The fields the rows of a list have. A field only some rows have counts too. */
export function fieldsOf(answer: unknown, list: string): AnswerField[] {
  const rows = at(answer, list);
  return Array.isArray(rows) ? leaves(rows.filter(isRow)) : [];
}

/** The single values in an answer, outside its lists of rows. */
export function valuesIn(answer: unknown): AnswerField[] {
  if (isRow(answer)) return leaves([answer], true);
  return answer === null || answer === undefined || typeof answer === "object"
    ? []
    : [{ pointer: "", label: "The whole answer", numeric: isNumber(answer), sample: sampleOf(answer) }];
}

/** The shape a chart can draw without any picking, or `undefined`. */
export function shapeAsIs(answer: unknown, list: string | undefined): DataShape | undefined {
  const value = list === undefined ? undefined : at(answer, list);
  if (!Array.isArray(value)) return undefined;
  if (bubbles(value).some((group) => group.series.length > 0)) return "bubbles";
  if (value.some((row) => isRow(row) && Array.isArray(row["series"])) && seriesOf(value, "").some((line) => line.series.length > 0)) return "series";
  return points(value).length > 0 ? "points" : undefined;
}

/** The ways of showing an answer that make sense for it, in the words the editor uses. */
export function kindsFor(answer: unknown, list: string | undefined): { kind: DatasetKind; label: string }[] {
  const rows = list !== undefined && fieldsOf(answer, list).length > 0;
  return [
    ...(rows
      ? ([
          { kind: "rows", label: "Its rows, in a table" },
          { kind: "values", label: "A name and a number from each row" },
          { kind: "count-by", label: "How many rows there are of each…" },
          { kind: "sum-by", label: "A total for each…" },
          { kind: "count", label: "How many rows there are, as one number" },
          { kind: "sum", label: "A total of all rows, as one number" },
        ] as const)
      : []),
    ...(shapeAsIs(answer, list) ? ([{ kind: "as-is", label: "A chart of it as it comes" }] as const) : []),
    ...(valuesIn(answer).length > 0 ? ([{ kind: "value", label: "One value from the answer" }] as const) : []),
  ];
}

/** What is picked for a person when an answer is read for the first time. */
export function firstChoice(answer: unknown): DatasetChoice {
  const list = listsIn(answer)[0]?.pointer;
  return choose(answer, { ...EMPTY_CHOICE, list, kind: kindsFor(answer, list)[0]?.kind ?? "rows" });
}

const EMPTY_CHOICE: DatasetChoice = { kind: "rows", list: undefined, fields: [], name: "", value: "", by: "", of: "", single: "", shape: "points" };

/** The choice on another list or another way of showing it, with something sensible wherever nothing is picked yet. */
export function choose(answer: unknown, choice: DatasetChoice): DatasetChoice {
  const fields = choice.list === undefined ? [] : fieldsOf(answer, choice.list);
  const has = (pointer: string) => fields.some((field) => field.pointer === pointer);
  const text = fields.find((field) => !field.numeric) ?? fields[0];
  const number = fields.find((field) => field.numeric && !/(^|\/)_?id$/i.test(field.pointer)) ?? fields.find((field) => field.numeric);
  const singles = valuesIn(answer);
  const kept = choice.fields.filter((field) => has(field.from));
  return {
    ...choice,
    fields: choice.kind === "rows" && kept.length === 0 ? titled(fields.slice(0, FIRST_FIELDS)) : kept,
    name: has(choice.name) ? choice.name : (text?.pointer ?? ""),
    value: has(choice.value) ? choice.value : (number?.pointer ?? ""),
    by: has(choice.by) ? choice.by : (text?.pointer ?? ""),
    of: has(choice.of) ? choice.of : (number?.pointer ?? ""),
    single: singles.some((field) => field.pointer === choice.single) ? choice.single : ((singles.find((field) => field.numeric) ?? singles[0])?.pointer ?? ""),
    shape: shapeAsIs(answer, choice.list) ?? choice.shape,
  };
}

/** Adds a field to the picked ones, or takes it away; the order is the order of the answer. */
export function toggle(fields: readonly AnswerField[], choice: DatasetChoice, pointer: string): DatasetChoice {
  const picked = new Set(choice.fields.map((field) => field.from));
  if (!picked.delete(pointer)) picked.add(pointer);
  const names = new Map(choice.fields.map((field) => [field.from, field.name]));
  return { ...choice, fields: titled(fields.filter((field) => picked.has(field.pointer)), names) };
}

/** The definition of what was picked. */
export function readingOf(choice: DatasetChoice): DatasetReading {
  const plain = { select: choice.list ?? "", columns: [], summarize: null };
  switch (choice.kind) {
    case "rows":
      return { ...plain, columns: choice.fields, shape: "rows" };
    case "values":
      return { ...plain, columns: [{ name: "name", from: choice.name }, { name: "value", from: choice.value }], shape: "points" };
    case "count-by":
      return { ...plain, summarize: { measure: "count", of: null, by: choice.by }, shape: "points" };
    case "sum-by":
      return { ...plain, summarize: { measure: "sum", of: choice.of, by: choice.by }, shape: "points" };
    case "count":
      return { ...plain, summarize: { measure: "count", of: null, by: null }, shape: "statistic" };
    case "sum":
      return { ...plain, summarize: { measure: "sum", of: choice.of, by: null }, shape: "statistic" };
    case "value":
      return { ...plain, select: choice.single, shape: "statistic" };
    case "as-is":
      return { ...plain, shape: choice.shape };
  }
}

/** What was picked to make a definition, so a saved dataset can be edited. */
export function choiceOf(reading: DatasetReading): DatasetChoice {
  const { select: list, columns, summarize, shape } = reading;
  const choice = { ...EMPTY_CHOICE, list, shape };
  if (summarize) {
    const grouped = typeof summarize.by === "string";
    const kind = summarize.measure === "count" ? (grouped ? "count-by" : "count") : grouped ? "sum-by" : "sum";
    return { ...choice, kind, by: summarize.by ?? "", of: summarize.of ?? "" };
  }
  if (shape === "statistic") return { ...choice, kind: "value", list: undefined, single: list };
  if (shape === "rows") return { ...choice, kind: "rows", fields: columns };
  const from = (name: string) => columns.find((column) => column.name === name)?.from;
  const [name, value] = [from("name"), from("value")];
  return name !== undefined && value !== undefined ? { ...choice, kind: "values", name, value } : { ...choice, kind: "as-is" };
}

/** What a definition shows, in a few words, for the list of datasets. */
export function describeReading(reading: DatasetReading): string {
  const { kind, by, of, fields } = choiceOf(reading);
  const field = (pointer: string) => labelOf(pathOf(pointer));
  switch (kind) {
    case "rows":
      return fields.length === 0 ? "Rows, with every field" : `Rows: ${fields.map((column) => column.name).join(", ")}`;
    case "values":
      return "A name and a number from each row";
    case "count-by":
      return `How many rows of each ${field(by)}`;
    case "sum-by":
      return `Total ${field(of)} for each ${field(by)}`;
    case "count":
      return "How many rows there are";
    case "sum":
      return `Total ${field(of)}`;
    case "value":
      return "One value";
    case "as-is":
      return "As the service sends it";
  }
}

/** Column titles: the last part of a field's place, or more of it where two fields would get the same one. */
function titled(fields: readonly AnswerField[], names: ReadonlyMap<string, string> = new Map()): { name: string; from: string }[] {
  const taken = new Set(names.values());
  return fields.map(({ pointer, label }) => {
    const kept = names.get(pointer);
    if (kept !== undefined) return { name: kept, from: pointer };
    const last = pathOf(pointer).at(-1) ?? label;
    let name = taken.has(last) || /^\d+$/.test(last) ? label : last;
    while (taken.has(name)) name += " ";
    taken.add(name);
    return { name, from: pointer };
  });
}

function leaves(rows: readonly Row[], outsideLists = false): AnswerField[] {
  const found = new Map<string, { path: string[]; numeric: boolean; sample: string | undefined }>();
  const visit = (value: unknown, path: string[]): void => {
    if (typeof value === "object" && value !== null) {
      if (path.length >= MAX_DEPTH || (outsideLists && isRows(value))) return;
      // Of a list inside a row, the first entry: a field is in the same place in every row.
      for (const [key, member] of Array.isArray(value) ? [["0", value[0]] as const] : Object.entries(value)) {
        if (member !== undefined) visit(member, [...path, key]);
      }
      return;
    }
    const pointer = pointerTo(path);
    const seen = found.get(pointer);
    if (!seen && found.size >= MAX_FIELDS) return;
    const field = seen ?? { path, numeric: true, sample: undefined };
    if (value !== null && value !== "") {
      field.numeric &&= isNumber(value);
      field.sample ??= sampleOf(value);
    }
    found.set(pointer, field);
  };
  for (const row of rows) visit(row, []);
  // Something that is empty in some rows and an object in others is not a value to pick.
  const pointers = [...found.keys()];
  return [...found.entries()]
    .filter(([pointer, field]) => field.sample !== undefined || !pointers.some((other) => other.startsWith(`${pointer}/`)))
    .map(([pointer, { path, numeric, sample }]) => ({ pointer, label: labelOf(path), numeric: numeric && sample !== undefined, sample: sample ?? "" }));
}

function isNumber(value: unknown): boolean {
  return typeof value === "number" || (typeof value === "string" && value.trim() !== "" && Number.isFinite(Number(value)));
}

function sampleOf(value: unknown): string {
  const text = String(value);
  return text.length > MAX_SAMPLE ? `${text.slice(0, MAX_SAMPLE)}…` : text;
}

const pointerTo = (path: readonly string[]) => path.map((part) => `/${part.replaceAll("~", "~0").replaceAll("/", "~1")}`).join("");
const pathOf = (pointer: string) => pointer.split("/").slice(1).map((part) => part.replaceAll("~1", "/").replaceAll("~0", "~"));
/** The place in words; an entry of a list counts from 1, as people do. */
const labelOf = (path: readonly string[]) => path.map((part) => (/^\d+$/.test(part) ? String(Number(part) + 1) : part)).join(" › ");

function at(answer: unknown, pointer: string): unknown {
  return pathOf(pointer).reduce<unknown>(
    (value, part) => (typeof value === "object" && value !== null ? (value as Row)[part] : undefined),
    answer,
  );
}
