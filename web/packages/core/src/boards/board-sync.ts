import type { JsonValue } from "../json-patch/json-patch.js";
import { ProblemError, type Problem } from "../problem/problem.js";
import type { BoardApi } from "./board-api.js";
import { changeKind, type ChangeKindName, type GadgetChange, type GadgetPlacement } from "./board-changes.js";
import { boardActions, type Transition } from "./board-actions.js";
import type { BoardDetails, BoardResource } from "./board-resources.js";
import type { BoardCopy, BoardStore, PendingChange } from "./board-store.js";

/** How a flush ended. */
export type FlushResult =
  | { readonly status: "synced" }
  /** The network is unreachable; the changes stay queued. */
  | { readonly status: "offline" }
  /** At least one board changed elsewhere and waits for the person to reload or reapply. */
  | { readonly status: "conflict"; readonly boardId: string; readonly problem: Problem }
  /** The server refused a change for good; the board waits for the person to reload it. */
  | { readonly status: "failed"; readonly boardId: string; readonly problem: Problem }
  /** No backend: standalone mode, where the local copy is the only copy. */
  | { readonly status: "standalone" }
  /** The server wants the person to sign in (again); the changes stay queued until they do. */
  | { readonly status: "signed-out" };

export interface BoardSyncOptions {
  /** New ids for what the person creates; UUIDs by default. */
  readonly newId?: () => string;
}

/**
 * The local first sync engine (plan, principle 6): every edit changes the local copy at once and joins
 * an outbox; {@link flush} sends the outbox in order with `If-Match`; {@link pull} brings in what
 * changed elsewhere. A stale change comes back as the `board-version-conflict` problem, and the board
 * waits for the person to {@link reload} it or {@link reapply} their changes. With no {@link BoardApi}
 * it is standalone: the local copy is the only one.
 *
 * Hosts call the edit methods from their board service, and show the state of the sync machine
 * (`sync-machine.ts`), which calls {@link flush}. Edits may arrive while a flush or a pull waits on the
 * network: every change to the store happens inside {@link exclusive}, after the network has answered,
 * on the copy as it is then, so neither overwrites the other (INC-01d3).
 */
export class BoardSync {
  private readonly newId: () => string;
  private lock: Promise<unknown> = Promise.resolve();

  constructor(
    private readonly store: BoardStore,
    private readonly api: BoardApi | undefined,
    options: BoardSyncOptions = {},
  ) {
    this.newId = options.newId ?? (() => crypto.randomUUID());
  }

  /** The boards to show: every local copy not deleted here. */
  async boards(): Promise<BoardCopy[]> {
    return (await this.store.copies()).filter((copy) => !copy.deleted);
  }

  async board(boardId: string): Promise<BoardCopy | undefined> {
    const copy = await this.store.copy(boardId);
    return copy?.deleted ? undefined : copy;
  }

  /** Creates a board here at once; returns its id. Rows are given by layout, such as `two_col_equal`. */
  async createBoard(
    details: BoardDetails & { title: string },
    rowLayouts: readonly string[] = [],
    ids: { boardId?: string; rowIds?: readonly string[] } = {},
  ): Promise<string> {
    const boardId = ids.boardId ?? this.newId();
    const rows = rowLayouts.map((structure, index) => ({ id: ids.rowIds?.[index] ?? this.newId(), structure }));
    await this.edit("createBoard", boardId, { details: { ...details }, rows });
    return boardId;
  }

  async describeBoard(boardId: string, details: BoardDetails): Promise<void> {
    await this.edit("describeBoard", boardId, { details: { ...details } });
  }

  async deleteBoard(boardId: string): Promise<void> {
    await this.edit("deleteBoard", boardId, {});
  }

  async addRow(boardId: string, structure: string): Promise<string> {
    const rowId = this.newId();
    await this.edit("addRow", boardId, { rowId, structure });
    return rowId;
  }

  /** Changes a row's layout; gadgets in columns the new layout lacks go to the bottom of its last column. */
  async changeRowLayout(boardId: string, rowId: string, structure: string): Promise<void> {
    await this.edit("changeRowLayout", boardId, { rowId, structure });
  }

  /** Gives a row its own width, such as `narrow`; `undefined` makes it follow the board's again. */
  async changeRowWidth(boardId: string, rowId: string, contentWidth: string | undefined): Promise<void> {
    await this.edit("changeRowWidth", boardId, { rowId, contentWidth: contentWidth ?? null });
  }

  async removeRow(boardId: string, rowId: string): Promise<void> {
    await this.edit("removeRow", boardId, { rowId });
  }

  async placeGadget(boardId: string, gadget: Omit<GadgetPlacement, "id"> & { id?: string }): Promise<string> {
    const id = gadget.id ?? this.newId();
    await this.edit("placeGadget", boardId, { gadget: { ...gadget, id } as unknown as JsonValue });
    return id;
  }

  async changeGadget(boardId: string, gadgetId: string, change: GadgetChange): Promise<void> {
    await this.edit("changeGadget", boardId, { gadgetId, change: { ...change } as unknown as JsonValue });
  }

  async removeGadget(boardId: string, gadgetId: string): Promise<void> {
    await this.edit("removeGadget", boardId, { gadgetId });
  }

  /**
   * Fires a lifecycle transition, such as `lock`, if the board's links offer it; otherwise throws, so a
   * host cannot send what the server would refuse. The board offers nothing until the server answers
   * (SPEC-INC-02, decision 14).
   */
  async transition(boardId: string, transition: Transition): Promise<void> {
    await this.edit("transitionBoard", boardId, { transition }, (copy) => {
      if (!copy || !boardActions(copy.board).has(transition)) {
        throw new Error(`board ${boardId} does not offer ${transition}`);
      }
    });
  }

  /**
   * Sends the outbox, oldest first. Each change goes with `If-Match` on its board's last known
   * version, and its answer's `ETag` becomes the next one. A board in trouble keeps its changes and
   * the rest still go; a network failure stops the flush and keeps everything queued.
   */
  async flush(): Promise<FlushResult> {
    if (!this.api) {
      return { status: "standalone" };
    }
    let worst: FlushResult = { status: "synced" };
    const stopped = new Set<string>();
    for (const change of await this.store.pending()) {
      if (stopped.has(change.boardId)) {
        continue;
      }
      const copy = await this.store.copy(change.boardId);
      if (copy?.trouble) {
        stopped.add(change.boardId);
        worst = worse(worst, troubleResult(change.boardId, copy.trouble.kind, copy.trouble.problem));
        continue;
      }
      const kind = changeKind(change.kind);
      try {
        const answer = await this.api.change(kind.request(change.args, change.boardId), kind.creates ? undefined : copy?.version);
        await this.exclusive(async () => {
          await this.store.dequeue(change.seq);
          const now = await this.store.copy(change.boardId);
          if (kind.deletes) {
            await this.store.remove(change.boardId);
          } else if (now) {
            const version = answer.version ?? now.version;
            const settled = !(await this.store.pending()).some((other) => other.boardId === change.boardId);
            await this.store.put({ ...now, board: fromServer(now.board, answer.body, settled), version });
          }
        });
      } catch (error) {
        if (!(error instanceof ProblemError)) {
          return { status: "offline" };
        }
        if (error.is("authentication-required")) {
          return { status: "signed-out" };
        }
        const trouble = { kind: error.is("board-version-conflict") ? ("conflict" as const) : ("failed" as const), problem: error.problem };
        await this.exclusive(async () => {
          const now = await this.store.copy(change.boardId);
          if (now) {
            await this.store.put({ ...now, trouble });
          }
        });
        stopped.add(change.boardId);
        worst = worse(worst, troubleResult(change.boardId, trouble.kind, trouble.problem));
      }
    }
    return worst;
  }

  /**
   * Brings in the server's boards. A board with changes still to send keeps its local copy; every other
   * board takes the server's, and one that is gone from the server goes here too. Until INC-02's event
   * feed, hosts pull on start, on focus, on reconnect, and after a conflict (SPEC-INC-01d, decision 5).
   */
  async pull(): Promise<void> {
    if (!this.api) {
      return;
    }
    const serverBoards = await this.api.boards();
    const copies = new Map<string, BoardCopy>();
    for (const board of serverBoards) {
      copies.set(board.id, { board, gadgets: await this.api.gadgetInstances(board.id), version: board.version });
    }
    // Decided after the network has answered: an edit made meanwhile keeps its board's local copy.
    await this.exclusive(async () => {
      const busy = new Set((await this.store.pending()).map((change) => change.boardId));
      for (const copy of copies.values()) {
        if (!busy.has(copy.board.id)) {
          await this.store.put(copy);
        }
      }
      for (const copy of await this.store.copies()) {
        if (!copies.has(copy.board.id) && !busy.has(copy.board.id)) {
          await this.store.remove(copy.board.id);
        }
      }
    });
  }

  /** Conflict remedy "reload": drops this client's changes to the board and takes the server's copy. */
  async reload(boardId: string): Promise<void> {
    const server = await this.serverCopy(boardId);
    await this.exclusive(async () => {
      await this.store.dropPending(boardId);
      if (server) {
        await this.store.put(server);
      } else {
        await this.store.remove(boardId);
      }
    });
  }

  /**
   * Conflict remedy "reapply my changes": takes the server's copy, applies this client's pending
   * changes to it again here, and leaves them queued to be sent on the new version. A change that no
   * longer fits (its gadget was removed elsewhere, say) is dropped, and its error is returned.
   */
  async reapply(boardId: string): Promise<Error[]> {
    const server = await this.serverCopy(boardId);
    if (!server) {
      await this.reload(boardId);
      return [new Error(`board ${boardId} was removed elsewhere`)];
    }
    return this.exclusive(async () => {
      let copy: BoardCopy = server;
      const dropped: Error[] = [];
      for (const change of (await this.store.pending()).filter((candidate) => candidate.boardId === boardId)) {
        try {
          copy = changeKind(change.kind).apply(copy, change.args, boardId);
        } catch (error) {
          await this.store.dequeue(change.seq);
          dropped.push(error as Error);
        }
      }
      await this.store.put({ ...copy, version: server.version });
      return dropped;
    });
  }

  private async serverCopy(boardId: string): Promise<BoardCopy | undefined> {
    if (!this.api) {
      return undefined;
    }
    try {
      const read = await this.api.board(boardId);
      return { board: read.body, gadgets: await this.api.gadgetInstances(boardId), version: read.version ?? read.body.version };
    } catch (error) {
      if (error instanceof ProblemError && error.is("resource-not-found")) {
        return undefined;
      }
      throw error;
    }
  }

  /** Applies a change here and queues it; the local copy changes before anything is sent. */
  private edit(kind: ChangeKindName, boardId: string, args: JsonValue, check?: (copy: BoardCopy | undefined) => void): Promise<PendingChange> {
    return this.exclusive(async () => {
      const copy = await this.store.copy(boardId);
      check?.(copy);
      await this.store.put(changeKind(kind).apply(copy, args, boardId));
      return this.store.enqueue({ boardId, kind, args });
    });
  }

  /** Runs one read, change, and write of the store at a time; never held across a network call. */
  private exclusive<T>(work: () => Promise<T>): Promise<T> {
    const result = this.lock.then(work);
    this.lock = result.catch(() => undefined);
    return result;
  }
}

/**
 * The local board after the server accepted a change (SPEC-INC-02, 02c1 scope 1). A board in the
 * answer is the server's own: it replaces the local one when nothing else for the board is waiting,
 * and otherwise lends only its state and links, so later local edits are kept.
 */
function fromServer(local: BoardResource, answer: unknown, settled: boolean): BoardResource {
  if (!isBoard(answer) || answer.id !== local.id) {
    return local;
  }
  return settled ? answer : { ...local, state: answer.state, _links: answer._links };
}

function isBoard(value: unknown): value is BoardResource {
  return typeof value === "object" && value !== null && (value as { "@type"?: unknown })["@type"] === "Board";
}

function troubleResult(boardId: string, kind: "conflict" | "failed", problem: Problem): FlushResult {
  return { status: kind, boardId, problem };
}

/** Conflict outranks a failure, which outranks success: the person sees the one they can act on first. */
function worse(a: FlushResult, b: FlushResult): FlushResult {
  const rank = { synced: 0, standalone: 0, offline: 3, "signed-out": 3, failed: 1, conflict: 2 } as const;
  return rank[b.status] > rank[a.status] ? b : a;
}
