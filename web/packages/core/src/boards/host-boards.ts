import type { JsonValue } from "../json-patch/json-patch.js";
import type { BoardSync } from "./board-sync.js";
import { boardHref, gadgetHref, type GadgetInstanceResource } from "./board-resources.js";
import { ROW_LAYOUT_COLUMNS } from "./row-layouts.js";
import type { BoardCopy } from "./board-store.js";

/**
 * The board model both hosts inherited from armature-ui (`IBoard` in each host): numeric ids, tabs, and
 * rows of columns of whole gadget objects. These types describe only what the mapping reads, so each host
 * keeps its own richer types.
 */
export interface HostGadget {
  componentType: string;
  title: string;
  instanceId: number;
  /**
   * The gadget instance's data source (`properties.dataSource`, INC-04a), carried on the host's object
   * so saving the gadget keeps it.
   */
  dataSource?: JsonValue;
  /**
   * Where its data is read (`arm:data`) and the board whose stream says when it changed, when it has a
   * data source and is on the server; and the id of the dataset (or of the endpoint) the data must come from,
   * when the source names one.
   */
  dataLink?: { readonly href: string; readonly boardId: string; readonly sourceId?: string };
}

export interface HostColumn<G extends HostGadget = HostGadget> {
  gadgets: G[];
}

export interface HostRow<G extends HostGadget = HostGadget> {
  columns: HostColumn<G>[];
  structure?: string;
}

export interface HostTab {
  title: string;
  id: number;
}

export interface HostBoard<G extends HostGadget = HostGadget> {
  id: number;
  /** Where the board is on the server; not there for a board a host makes up, such as an empty one. */
  href?: string;
  title: string;
  description: string;
  structure: string;
  icon?: string;
  contentWidth?: string;
  /** The picture beside the board's heading, as the server keeps it; {@link boardIllustration} says which to show. */
  illustration?: string;
  /** 0 parent, 1 child: the hosts' `Hiearchy` enum. */
  relationship: number;
  tabs: HostTab[];
  rows: HostRow<G>[];
}

/**
 * What stays in this browser and is not part of a board (SPEC-INC-01d, decision 9): the board shown
 * last, and how boards are paired as tabs.
 */
export interface BoardPreferences {
  lastSelectedBoard: number;
  tabs: Record<string, { relationship: number; tabs: HostTab[] }>;
  /** Board numbers in the order the person made them, which is the order the board list shows. */
  order: number[];
}

/**
 * A board's or gadget's number on screen: the first 13 hex digits of its UUID, 52 bits, exact in a
 * JavaScript number (SPEC-INC-01d, decision 8). No table of ids is stored.
 */
export function numberOf(uuid: string): number {
  return Number.parseInt(uuid.replaceAll("-", "").slice(0, 13), 16);
}

/**
 * A UUID whose number is `n`, for boards and gadgets migrated from `localStorage`, so their numbers (and
 * the preferences that name them) stay the same. The rest is random.
 */
export function uuidFor(n: number, random: () => string = () => crypto.randomUUID()): string {
  const head = Math.trunc(n).toString(16).padStart(13, "0");
  if (head.length > 13) {
    throw new Error(`${n} is too large to keep as a board number`);
  }
  const tail = random().replaceAll("-", "").slice(13);
  const hex = head + tail;
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20, 32)}`;
}

/**
 * A board copy as the hosts show it. Each gadget is the host's own object, kept whole in the gadget
 * instance's `properties.gadget` (SPEC-INC-01d, decision 10), with its number from its UUID.
 */
export function toHostBoard<G extends HostGadget>(copy: BoardCopy, preferences: BoardPreferences): HostBoard<G> {
  const id = numberOf(copy.board.id);
  const byId = new Map(copy.gadgets.map((gadget) => [gadget.id, gadget]));
  const rows = copy.board.rows.map((row) => ({
    structure: row.structure,
    columns: row.columns.map((column) => ({
      gadgets: column.gadgetInstance.flatMap((ref) => {
        const instance = byId.get(ref.id);
        const gadget = instance ? hostGadgetOf<G>(instance) : undefined;
        return gadget ? [gadget] : [];
      }),
    })),
  }));
  const tabbing = preferences.tabs[String(id)];
  return {
    id,
    href: boardHref(copy.board.id),
    title: copy.board.title,
    description: copy.board.description ?? "",
    structure: rows[0]?.structure ?? "",
    ...(copy.board.icon === undefined ? {} : { icon: copy.board.icon }),
    ...(copy.board.contentWidth === undefined ? {} : { contentWidth: copy.board.contentWidth }),
    ...(copy.board.illustration === undefined ? {} : { illustration: copy.board.illustration }),
    relationship: tabbing?.relationship ?? 0,
    tabs: tabbing?.tabs ?? [{ title: copy.board.title, id }],
    rows,
  };
}

/**
 * A gadget instance as the host shows it: the host's own object from `properties.gadget`, its title, its
 * number from its UUID, and its data source with the link to read it (INC-04). A gadget whose data comes
 * from a capability has no data source picker: it would say Manual, which is not where the data comes from.
 * The picker shows the dataset of a gadget that was made without it, by the assistant.
 */
export function hostGadgetOf<G extends HostGadget>(instance: GadgetInstanceResource): G | undefined {
  const properties = instance.properties as { gadget?: G; dataSource?: JsonValue } | undefined;
  const stored = properties?.gadget;
  if (!stored) return undefined;
  const { dataSource: _ignored, dataLink: _alsoIgnored, ...own } = stored;
  const source = properties?.dataSource;
  const sourceId = isSource(source) ? sourceIdOf(source) : undefined;
  const datasetId = isSource(source) ? idOf(source, "dataset") : undefined;
  return {
    ...(isSource(source) && "capability" in source ? withoutPicker(own) : datasetId === undefined ? own : withPicked(own, datasetId)),
    title: instance.title ?? stored.title,
    instanceId: numberOf(instance.id),
    ...(isSource(source) ? { dataSource: source, dataLink: { href: `${gadgetHref(instance.id)}/data`, boardId: instance.board.id, ...(sourceId === undefined ? {} : { sourceId }) } } : {}),
  } as G;
}

/**
 * A gadget as the server keeps it: the host's object (without its number, data source, or data link) under
 * `gadget`, and its data source under `dataSource`. Choosing a dataset in the gadget's `dataSource`
 * property (the data source picker) makes it a `DatasetSource` the server polls. With the picker on Manual, a
 * source the picker made goes, so the gadget draws its typed in values, and any other source (a
 * capability's, a pinned answer's) stays.
 */
export function gadgetProperties(gadget: HostGadget): Record<string, JsonValue> {
  const { instanceId: _instanceId, dataSource, dataLink: _dataLink, ...rest } = gadget;
  const source = sourceToSave(pickerValue(rest), isSource(dataSource) ? dataSource : undefined);
  return {
    gadget: JSON.parse(JSON.stringify(rest)) as JsonValue,
    ...(source === undefined ? {} : { dataSource: JSON.parse(JSON.stringify(source)) as JsonValue }),
  };
}

function isSource(value: unknown): value is { [key: string]: JsonValue } {
  return typeof value === "object" && value !== null && !Array.isArray(value) && typeof (value as { "@type"?: unknown })["@type"] === "string";
}

function idOf(source: { [key: string]: JsonValue } | undefined, named: "dataset" | "endpoint"): string | undefined {
  const reference = source?.[named] as { id?: unknown } | undefined;
  return typeof reference?.id === "string" ? reference.id : undefined;
}

function sourceIdOf(source: { [key: string]: JsonValue } | undefined): string | undefined {
  return idOf(source, "dataset") ?? idOf(source, "endpoint");
}

/** What the data source picker saves for no dataset, in both hosts and in `library.json`; never a dataset's id. */
const MANUAL = "manual";

/** The data source to save, from what the picker says (undefined without a picker) and the current one. */
function sourceToSave(
  picker: string | undefined,
  current: { [key: string]: JsonValue } | undefined,
): { [key: string]: JsonValue } | undefined {
  if (picker === undefined) return current;
  if (picker === "" || picker === MANUAL) return isPickedSource(current) ? undefined : current;
  return sourceIdOf(current) === picker ? current : pickedSource(picker);
}

function pickedSource(datasetId: string): { [key: string]: JsonValue } {
  return { "@type": "DatasetSource", dataset: { id: datasetId }, updateMode: "poll" };
}

/** What the picker made before there were datasets (until INC-14b), which gadgets still have. */
function pickedEndpoint(endpointId: string): { [key: string]: JsonValue } {
  return { "@type": "RestSource", endpoint: { id: endpointId }, updateMode: "poll" };
}

/** Whether the picker made the source: it has what {@link pickedSource} or
 * {@link pickedEndpoint} gives and no more, such as a path or a capability. */
function isPickedSource(source: { [key: string]: JsonValue } | undefined): boolean {
  const id = sourceIdOf(source);
  if (source === undefined || id === undefined) return false;
  const made = "dataset" in source ? pickedSource(id) : pickedEndpoint(id);
  return Object.keys(source).length === Object.keys(made).length
    && source["@type"] === made["@type"]
    && source["updateMode"] === made["updateMode"];
}

/** The gadget with its picker on this dataset. */
function withPicked(gadget: object, datasetId: string): object {
  return withProperties(gadget, (properties) => properties.map((property) => (property.key === "dataSource" ? { ...property, value: datasetId } : property)));
}

/** The gadget without its data source picker. */
function withoutPicker(gadget: object): object {
  return withProperties(gadget, (properties) => properties.filter((property) => property.key !== "dataSource"));
}

function withProperties(gadget: object, change: (properties: { key?: string }[]) => { key?: string }[]): object {
  const pages = (gadget as { propertyPages?: { properties?: { key?: string }[] }[] }).propertyPages;
  if (!pages) return gadget;
  return { ...gadget, propertyPages: pages.map((page) => ({ ...page, ...(page.properties ? { properties: change(page.properties) } : {}) })) };
}

/** The value of the gadget's `dataSource` property (the data source picker), or undefined when it has none. */
function pickerValue(gadget: object): string | undefined {
  const pages = (gadget as { propertyPages?: { properties?: { key?: string; value?: unknown }[] }[] }).propertyPages ?? [];
  const property = pages.flatMap((page) => page.properties ?? []).find((candidate) => candidate.key === "dataSource");
  if (property === undefined) return undefined;
  return typeof property.value === "string" ? property.value : "";
}

/**
 * Makes a board's rows what the host now shows (after a layout change or a drag and drop) with the
 * fewest changes: rows are matched by position; new rows are added, rows whose layout grows change first
 * (so the columns exist), every column whose gadgets differ is placed again in order, gadgets no longer
 * shown are removed, and then shrinking layouts change and extra rows go.
 */
export async function replaceRows(sync: BoardSync, copy: BoardCopy, rows: readonly HostRow[], fallbackStructure = ""): Promise<void> {
  const boardId = copy.board.id;
  const structures = rows.map((row) => row.structure || fallbackStructure || "one_col");
  const rowIds = copy.board.rows.slice(0, rows.length).map((row) => row.id);
  for (let index = rowIds.length; index < rows.length; index++) {
    rowIds.push(await sync.addRow(boardId, structures[index]!));
  }
  const columnsOf = (structure: string) => (structure ? ROW_LAYOUT_COLUMNS[structure] ?? 1 : 1);
  const shrinking: { rowId: string; structure: string }[] = [];
  for (let index = 0; index < Math.min(copy.board.rows.length, rows.length); index++) {
    const current = copy.board.rows[index]!;
    if (current.structure !== structures[index]) {
      if (columnsOf(structures[index]!) >= current.columns.length) {
        await sync.changeRowLayout(boardId, current.id, structures[index]!);
      } else {
        shrinking.push({ rowId: current.id, structure: structures[index]! });
      }
    }
  }
  const byNumber = new Map(copy.gadgets.map((gadget) => [numberOf(gadget.id), gadget]));
  const shown = new Set<string>();
  for (const [rowIndex, row] of rows.entries()) {
    for (const [column, { gadgets }] of row.columns.entries()) {
      const wanted = gadgets.flatMap((gadget) => {
        const instance = byNumber.get(gadget.instanceId);
        return instance ? [instance.id] : [];
      });
      wanted.forEach((id) => shown.add(id));
      const current = copy.board.rows[rowIndex]?.columns[column]?.gadgetInstance.map((ref) => ref.id) ?? [];
      if (wanted.join() !== current.join() || copy.board.rows[rowIndex]?.id !== rowIds[rowIndex]) {
        for (const [order, id] of wanted.entries()) {
          await sync.changeGadget(boardId, id, { rowId: rowIds[rowIndex]!, column, order });
        }
      }
    }
  }
  for (const gadget of copy.gadgets) {
    if (!shown.has(gadget.id)) {
      await sync.removeGadget(boardId, gadget.id);
    }
  }
  for (const change of shrinking) {
    await sync.changeRowLayout(boardId, change.rowId, change.structure);
  }
  for (const row of copy.board.rows.slice(rows.length)) {
    await sync.removeRow(boardId, row.id);
  }
}


/** The one `localStorage` blob both hosts used before INC-01d2 (`IBoardCollection`). */
export interface LegacyBoardCollection {
  lastSelectedBoard: number;
  boardList: HostBoard[];
}

/**
 * Moves the boards from the old `localStorage` blob into the engine, once (plan, principle 6: "a one time
 * migration moves existing boards"). Each board and gadget keeps its number, through {@link uuidFor};
 * tabs and the last selected board become {@link BoardPreferences}, which it returns.
 */
export async function migrateLegacyBoards(sync: BoardSync, legacy: LegacyBoardCollection): Promise<BoardPreferences> {
  const preferences: BoardPreferences = { lastSelectedBoard: legacy.lastSelectedBoard, tabs: {}, order: [] };
  for (const board of legacy.boardList) {
    const boardId = uuidFor(board.id);
    const structures = board.rows.map((row) => row.structure || board.structure || "one_col");
    await sync.createBoard(
      {
        title: board.title,
        description: board.description ?? "",
        ...(board.icon === undefined ? {} : { icon: board.icon }),
        ...(board.contentWidth === undefined ? {} : { contentWidth: board.contentWidth }),
      },
      structures,
      { boardId },
    );
    const rowIds = (await sync.board(boardId))!.board.rows.map((row) => row.id);
    for (const [rowIndex, row] of board.rows.entries()) {
      for (const [column, { gadgets }] of row.columns.entries()) {
        for (const gadget of gadgets) {
          await sync.placeGadget(boardId, {
            id: uuidFor(gadget.instanceId),
            type: gadget.componentType,
            title: gadget.title,
            rowId: rowIds[rowIndex]!,
            column: Math.min(column, (ROW_LAYOUT_COLUMNS[structures[rowIndex]!] ?? 1) - 1),
            properties: gadgetProperties(gadget),
          });
        }
      }
    }
    preferences.tabs[String(board.id)] = { relationship: board.relationship, tabs: board.tabs };
    preferences.order.push(board.id);
  }
  return preferences;
}
