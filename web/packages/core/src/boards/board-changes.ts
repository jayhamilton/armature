import { applyPatch, type JsonPatchOperation, type JsonValue } from "../json-patch/json-patch.js";
import { awaitingServer, type Transition } from "./board-actions.js";
import { detailsPatch, type ChangeRequest } from "./board-api.js";
import {
  boardHref,
  gadgetHref,
  rowHref,
  type BoardDetails,
  type BoardResource,
  type GadgetInstanceResource,
  type RowResource,
} from "./board-resources.js";
import { ROW_LAYOUT_COLUMNS } from "./row-layouts.js";
import type { BoardCopy } from "./board-store.js";

/** A gadget to place: its id is chosen here, like every id the client creates (SPEC-INC-01d, decision 2). */
export interface GadgetPlacement {
  readonly id: string;
  readonly type: string;
  readonly title?: string;
  readonly rowId: string;
  readonly column: number;
  /** Position in the column; last when left out. */
  readonly order?: number;
  readonly properties?: Record<string, JsonValue>;
}

/** What may change about a placed gadget; anything left out stays as it is. */
export interface GadgetChange {
  readonly title?: string;
  readonly properties?: Record<string, JsonValue>;
  readonly rowId?: string;
  readonly column?: number;
  readonly order?: number;
}

/**
 * One kind of change: how it changes the local copy, and the request that makes it on the server.
 * Keeping both in one place is what lets the engine apply a change now, send it later, and apply it
 * again on a newer copy after a conflict.
 */
export interface ChangeKind<A> {
  /** Creates send no `If-Match`: there is no version yet, and a repeat is harmless (client ids). */
  readonly creates?: boolean;
  /** Deletes leave no copy once the server accepts them. */
  readonly deletes?: boolean;
  apply(copy: BoardCopy | undefined, args: A, boardId: string): BoardCopy;
  request(args: A, boardId: string): ChangeRequest;
}

/**
 * Every change the engine knows, by name. A new kind of change is a new entry; the engine never
 * tests which kind it holds.
 *
 * @pattern Strategy with registry
 * @role Registry
 * @principle Open/Closed: a new change is a new entry, the engine is unchanged
 */
export const CHANGE_KINDS = {
  createBoard: {
    creates: true,
    apply: (_copy, args: { details: BoardDetails & { title: string }; rows: { id: string; structure: string }[] }, boardId) => ({
      board: {
        id: boardId,
        href: boardHref(boardId),
        "@type": "Board",
        state: "DRAFT",
        version: 0,
        ...args.details,
        rows: args.rows.map((row) => newRow(boardId, row.id, row.structure)),
      },
      gadgets: [],
      version: undefined,
    }),
    request: (args, boardId) => ({
      method: "POST",
      path: "/board",
      contentType: "application/json",
      body: { id: boardId, ...args.details, rows: args.rows },
    }),
  } satisfies ChangeKind<{ details: BoardDetails & { title: string }; rows: { id: string; structure: string }[] }>,

  describeBoard: {
    apply: (copy, args: { details: BoardDetails }) => {
      const current = existing(copy);
      return { ...current, board: applyPatch(asJson(current.board), detailsPatch({ ...args.details })) as unknown as BoardResource };
    },
    request: (args, boardId) => ({
      method: "PATCH",
      path: boardHref(boardId),
      contentType: "application/json-patch+json",
      body: detailsPatch({ ...args.details }),
    }),
  } satisfies ChangeKind<{ details: BoardDetails }>,

  /**
   * A lifecycle transition (SPEC-INC-02, 02c1). Here it changes no state, because only the server knows
   * where the lifecycle leads; it withdraws every action until the server answers with the board's new
   * state and links (decision 14).
   */
  transitionBoard: {
    apply: (copy, _args: { transition: Transition }) => {
      const current = existing(copy);
      return { ...current, board: { ...current.board, _links: awaitingServer(current.board._links) } };
    },
    request: (args, boardId) => ({ method: "POST", path: `${boardHref(boardId)}/${args.transition}` }),
  } satisfies ChangeKind<{ transition: Transition }>,

  deleteBoard: {
    deletes: true,
    apply: (copy) => ({ ...existing(copy), deleted: true }),
    request: (_args, boardId) => ({ method: "DELETE", path: boardHref(boardId) }),
  } satisfies ChangeKind<Record<string, never>>,

  addRow: {
    apply: (copy, args: { rowId: string; structure: string }, boardId) => {
      const current = existing(copy);
      return { ...current, board: { ...current.board, rows: [...current.board.rows, newRow(boardId, args.rowId, args.structure)] } };
    },
    request: (args, boardId) => ({
      method: "POST",
      path: `${boardHref(boardId)}/row`,
      contentType: "application/json",
      body: { id: args.rowId, structure: args.structure },
    }),
  } satisfies ChangeKind<{ rowId: string; structure: string }>,

  changeRowLayout: {
    apply: (copy, args: { rowId: string; structure: string }, boardId) => {
      const current = existing(copy);
      const row = current.board.rows.find((candidate) => candidate.id === args.rowId);
      if (!row) {
        throw new Error(`board ${boardId} has no row ${args.rowId}`);
      }
      const columns = newRow(boardId, row.id, args.structure).columns.length;
      // As the server does: gadgets in columns the new layout lacks go to the bottom of its last column.
      const last = columns - 1;
      const kept = current.gadgets.filter((gadget) => gadget.row.id !== row.id || gadget.column <= last);
      const moved = current.gadgets
        .filter((gadget) => gadget.row.id === row.id && gadget.column > last)
        .sort((a, b) => a.column - b.column || a.order - b.order);
      const bottom = inColumn(kept, row.id, last).length;
      const gadgets = [...kept, ...moved.map((gadget, index) => ({ ...gadget, column: last, order: bottom + index }))];
      const rows = current.board.rows.map((candidate) =>
        candidate.id === row.id ? { ...candidate, structure: args.structure, columns: newRow(boardId, row.id, args.structure).columns } : candidate,
      );
      return laidOut({ ...current, board: { ...current.board, rows }, gadgets });
    },
    request: (args, boardId) => ({
      method: "PATCH",
      path: rowHref(boardId, args.rowId),
      contentType: "application/json-patch+json",
      body: [{ op: "add", path: "/structure", value: args.structure }],
    }),
  } satisfies ChangeKind<{ rowId: string; structure: string }>,

  /** Gives a row its own width, or with `null` the board's again (INC-11b). */
  changeRowWidth: {
    apply: (copy, args: { rowId: string; contentWidth: string | null }, boardId) => {
      const current = existing(copy);
      if (!current.board.rows.some((row) => row.id === args.rowId)) {
        throw new Error(`board ${boardId} has no row ${args.rowId}`);
      }
      const rows = current.board.rows.map((row) => {
        if (row.id !== args.rowId) return row;
        const { contentWidth: _was, ...rest } = row;
        return args.contentWidth === null ? rest : { ...rest, contentWidth: args.contentWidth };
      });
      return { ...current, board: { ...current.board, rows } };
    },
    request: (args, boardId) => ({
      method: "PATCH",
      path: rowHref(boardId, args.rowId),
      contentType: "application/json-patch+json",
      body: [{ op: "add", path: "/contentWidth", value: args.contentWidth }],
    }),
  } satisfies ChangeKind<{ rowId: string; contentWidth: string | null }>,

  removeRow: {
    apply: (copy, args: { rowId: string }) => {
      const current = existing(copy);
      return laidOut({
        ...current,
        board: { ...current.board, rows: current.board.rows.filter((row) => row.id !== args.rowId) },
        gadgets: current.gadgets.filter((gadget) => gadget.row.id !== args.rowId),
      });
    },
    request: (args, boardId) => ({ method: "DELETE", path: rowHref(boardId, args.rowId) }),
  } satisfies ChangeKind<{ rowId: string }>,

  placeGadget: {
    apply: (copy, args: { gadget: GadgetPlacement }, boardId) => {
      const g = args.gadget;
      const placed: GadgetInstanceResource = {
        id: g.id,
        href: gadgetHref(g.id),
        "@type": g.type,
        "@baseType": "GadgetInstance",
        ...(g.title === undefined ? {} : { title: g.title }),
        board: { id: boardId, href: boardHref(boardId), "@type": "Board" },
        row: { id: g.rowId, href: rowHref(boardId, g.rowId), "@type": "BoardRow" },
        column: g.column,
        order: g.order ?? Number.MAX_SAFE_INTEGER,
        properties: g.properties ?? {},
      };
      return place(existing(copy), placed);
    },
    request: (args, boardId) => {
      const g = args.gadget;
      return {
        method: "POST",
        path: "/gadgetInstance",
        contentType: "application/json",
        body: {
          id: g.id,
          "@type": g.type,
          title: g.title,
          board: { id: boardId },
          row: { id: g.rowId },
          column: g.column,
          ...(g.order === undefined ? {} : { order: g.order }),
          properties: g.properties ?? {},
        },
      };
    },
  } satisfies ChangeKind<{ gadget: GadgetPlacement }>,

  changeGadget: {
    apply: (copy, args: { gadgetId: string; change: GadgetChange }, boardId) => {
      const current = existing(copy);
      const gadget = current.gadgets.find((candidate) => candidate.id === args.gadgetId);
      if (!gadget) {
        throw new Error(`no gadget instance ${args.gadgetId} on board ${boardId}`);
      }
      const c = args.change;
      return place(current, {
        ...gadget,
        ...(c.title === undefined ? {} : { title: c.title }),
        ...(c.properties === undefined ? {} : { properties: c.properties }),
        ...(c.rowId === undefined ? {} : { row: { id: c.rowId, href: rowHref(boardId, c.rowId), "@type": "BoardRow" } }),
        ...(c.column === undefined ? {} : { column: c.column }),
        ...(c.order === undefined ? {} : { order: c.order }),
      });
    },
    request: (args) => {
      const c = args.change;
      const operations: JsonPatchOperation[] = [];
      if (c.title !== undefined) operations.push({ op: "add", path: "/title", value: c.title });
      if (c.properties !== undefined) operations.push({ op: "add", path: "/properties", value: c.properties });
      if (c.rowId !== undefined) operations.push({ op: "add", path: "/row", value: { id: c.rowId } });
      if (c.column !== undefined) operations.push({ op: "add", path: "/column", value: c.column });
      if (c.order !== undefined) operations.push({ op: "add", path: "/order", value: c.order });
      return { method: "PATCH", path: gadgetHref(args.gadgetId), contentType: "application/json-patch+json", body: operations };
    },
  } satisfies ChangeKind<{ gadgetId: string; change: GadgetChange }>,

  removeGadget: {
    apply: (copy, args: { gadgetId: string }) => {
      const current = existing(copy);
      return laidOut({ ...current, gadgets: current.gadgets.filter((gadget) => gadget.id !== args.gadgetId) });
    },
    request: (args) => ({ method: "DELETE", path: gadgetHref(args.gadgetId) }),
  } satisfies ChangeKind<{ gadgetId: string }>,
} as const;

export type ChangeKindName = keyof typeof CHANGE_KINDS;

/** The kind registered under a name, or an error for a name this version does not know. */
export function changeKind(name: string): ChangeKind<JsonValue> {
  const kind = (CHANGE_KINDS as Record<string, ChangeKind<never>>)[name];
  if (!kind) {
    throw new Error(`no change kind "${name}"`);
  }
  return kind as unknown as ChangeKind<JsonValue>;
}

function existing(copy: BoardCopy | undefined): BoardCopy {
  if (!copy) {
    throw new Error("the board is not in the local store");
  }
  return copy;
}

function newRow(boardId: string, rowId: string, structure: string): RowResource {
  const columns = ROW_LAYOUT_COLUMNS[structure];
  if (columns === undefined) {
    throw new Error(`"${structure}" is not a row layout`);
  }
  return {
    id: rowId,
    href: rowHref(boardId, rowId),
    "@type": "BoardRow",
    structure,
    columns: Array.from({ length: columns }, () => ({ gadgetInstance: [] })),
  };
}

/**
 * Puts a gadget at its order in its column, as the server's `Board.withGadgetPlaced` does: the order
 * is clamped to the column, and the column renumbered 0, 1, 2.
 */
function place(copy: BoardCopy, gadget: GadgetInstanceResource): BoardCopy {
  const row = copy.board.rows.find((candidate) => candidate.id === gadget.row.id);
  if (!row || gadget.column < 0 || gadget.column >= row.columns.length) {
    throw new Error(`board ${copy.board.id} has no row ${gadget.row.id} with column ${gadget.column}`);
  }
  const others = copy.gadgets.filter((candidate) => candidate.id !== gadget.id);
  const column = inColumn(others, gadget.row.id, gadget.column);
  column.splice(Math.min(Math.max(gadget.order, 0), column.length), 0, gadget);
  const renumbered = column.map((member, order) => ({ ...member, order }));
  const rest = others.filter((candidate) => !column.includes(candidate));
  return laidOut({ ...copy, gadgets: [...rest, ...renumbered] });
}

function inColumn(gadgets: readonly GadgetInstanceResource[], rowId: string, column: number): GadgetInstanceResource[] {
  return gadgets
    .filter((gadget) => gadget.row.id === rowId && gadget.column === column)
    .sort((a, b) => a.order - b.order);
}

/** Rebuilds each row's columns from the gadgets, the way the server represents them. */
function laidOut(copy: BoardCopy): BoardCopy {
  const rows = copy.board.rows.map((row) => ({
    ...row,
    columns: row.columns.map((_column, index) => ({
      gadgetInstance: inColumn(copy.gadgets, row.id, index).map((gadget) => ({
        id: gadget.id,
        href: gadget.href,
        "@type": gadget["@type"],
      })),
    })),
  }));
  return { ...copy, board: { ...copy.board, rows } };
}

function asJson(value: unknown): JsonValue {
  return value as JsonValue;
}
