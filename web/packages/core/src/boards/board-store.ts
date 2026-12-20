import type { JsonValue } from "../json-patch/json-patch.js";
import type { Problem } from "../problem/problem.js";
import type { BoardResource, GadgetInstanceResource } from "./board-resources.js";

/** Why a board's changes stopped going out, until the person chooses what to do. */
export interface Trouble {
  /** `conflict`: the board changed elsewhere (412). `failed`: the server refused a change for good. */
  readonly kind: "conflict" | "failed";
  readonly problem: Problem;
}

/** The local copy of one board: what the person sees, including changes not sent yet. */
export interface BoardCopy {
  readonly board: BoardResource;
  readonly gadgets: readonly GadgetInstanceResource[];
  /** The server version the pending changes build on; undefined until the board reaches the server. */
  readonly version: number | undefined;
  /** Deleted here, and the delete not sent yet: kept so a conflict can still be resolved. */
  readonly deleted?: boolean;
  readonly trouble?: Trouble;
}

/**
 * A change made here and not yet accepted by the server. It is data (a kind and its arguments), so
 * the engine can apply it to the local copy now, send it later, and apply it again on a newer copy
 * after a conflict.
 */
export interface PendingChange {
  /** Order of making; changes are sent in this order. */
  readonly seq: number;
  readonly boardId: string;
  readonly kind: string;
  readonly args: JsonValue;
}

/**
 * Where the local copies and the outbox are kept. In memory for standalone mode and tests; IndexedDB
 * in the browser (INC-01d2). Both pass `board-store.contract.ts`.
 *
 * @pattern Adapter
 * @role Target
 * @principle Liskov substitution: every adapter passes the same contract
 */
export interface BoardStore {
  copies(): Promise<BoardCopy[]>;
  copy(boardId: string): Promise<BoardCopy | undefined>;
  put(copy: BoardCopy): Promise<void>;
  remove(boardId: string): Promise<void>;
  /** The outbox, oldest first. */
  pending(): Promise<PendingChange[]>;
  enqueue(change: Omit<PendingChange, "seq">): Promise<PendingChange>;
  dequeue(seq: number): Promise<void>;
  /** Drops every pending change to one board, for example when the person reloads it. */
  dropPending(boardId: string): Promise<void>;
}
