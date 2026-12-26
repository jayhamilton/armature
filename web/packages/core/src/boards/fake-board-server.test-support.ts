import { applyPatch, type JsonPatchOperation, type JsonValue } from "../json-patch/json-patch.js";
import { PROBLEM_TYPE_BASE, type Problem } from "../problem/problem.js";
import { CHANGE_KINDS } from "./board-changes.js";
import type { BoardResource } from "./board-resources.js";
import type { BoardCopy } from "./board-store.js";

/**
 * Just enough of the board resources, in memory, for the sync engine's tests: client chosen ids,
 * repeated creates, `If-Match` and `ETag`, the `board-version-conflict` problem, paging headers. It
 * keeps each board as a {@link BoardCopy} and changes it with the same change kinds as the client,
 * because what is under test is the engine, not the layout rules.
 */
export class FakeBoardServer {
  readonly boards = new Map<string, BoardCopy>();
  /** While true, every request fails as an unreachable network does. */
  offline = false;
  /** While true, every request is answered `401 authentication-required`, as when a session ends. */
  signedOut = false;
  /** When set, every answer waits for it: a slow network, so a test can edit while a request is out. */
  hold: Promise<void> | undefined;
  /** Paths answered with `403 not-permitted`. */
  readonly refused = new Set<string>();
  readonly requests: string[] = [];
  /** While true, boards carry `_links` and the transitions work, as the backend since INC-02a. */
  offersLinks = false;
  /** Relations left out of every board's links, as when the person may not take that action. */
  readonly withheld = new Set<string>();

  readonly fetch = (async (input: string, init: RequestInit = {}) => {
    if (this.offline) {
      throw new TypeError("fetch failed");
    }
    const url = new URL(input, "http://server");
    const method = init.method ?? "GET";
    this.requests.push(`${method} ${url.pathname}`);
    await this.hold;
    if (this.signedOut) {
      return problem(401, "authentication-required", "Sign in to use this resource");
    }
    if (this.refused.has(url.pathname)) {
      return problem(403, "not-permitted", "You may not do this");
    }
    const headers = (init.headers ?? {}) as Record<string, string>;
    const body = init.body ? (JSON.parse(init.body as string) as Record<string, JsonValue>) : {};
    return this.handle(method, url, headers["If-Match"], body);
  }) as unknown as typeof fetch;

  /** A change made by someone else, straight on the server: the next version of the board. */
  changeElsewhere(boardId: string, title: string): void {
    const copy = this.boards.get(boardId)!;
    this.save({ ...copy, board: { ...copy.board, title } });
  }

  /** A change of state straight on the server, as someone else's transition would be. */
  setStateElsewhere(boardId: string, state: string): void {
    const copy = this.boards.get(boardId)!;
    this.save({ ...copy, board: { ...copy.board, state } });
  }

  /** A gadget's properties changed straight on the server, as another device or the demo setup would (INC-04e). */
  changeGadgetElsewhere(gadgetId: string, properties: Record<string, JsonValue>): void {
    const boardId = this.boardHolding(gadgetId);
    this.save(CHANGE_KINDS.changeGadget.apply(this.boards.get(boardId)!, { gadgetId, change: { properties } as never }, boardId));
  }

  /**
   * A gadget added straight on the server in a new one column row, as pinning an answer does (INC-05c).
   * Returns the gadget's id.
   */
  addGadgetElsewhere(boardId: string, type: string, title: string, properties: Record<string, JsonValue>): string {
    const rowId = crypto.randomUUID();
    const id = crypto.randomUUID();
    const withRow = CHANGE_KINDS.addRow.apply(this.boards.get(boardId)!, { rowId, structure: "one_col" }, boardId);
    this.save(CHANGE_KINDS.placeGadget.apply(withRow, { gadget: { id, type, title, rowId, column: 0, properties } }, boardId));
    return id;
  }

  /** The board as the server sends it: with links when it offers them. */
  private sent(board: BoardResource): BoardResource {
    if (!this.offersLinks) {
      return board;
    }
    const href = `/board/${board.id}`;
    const links: Record<string, unknown> = { self: { href }, curies: [{ name: "arm", href: "https://jayhamilton.github.io/armature/relations/{rel}", templated: true }] };
    const offer = (rel: string, target: string) => {
      if (!this.withheld.has(rel)) links[rel] = { href: target };
    };
    if (EDITABLE.has(board.state)) offer("arm:configure", href);
    offer("arm:remove", href);
    offer("arm:share", `${href}/roleAssignment`);
    for (const [name, [from]] of Object.entries(LIFECYCLE)) {
      if (from === board.state) offer(`arm:${name}`, `${href}/${name}`);
    }
    return { ...board, _links: links as BoardResource["_links"] };
  }

  private handle(method: string, url: URL, ifMatch: string | undefined, body: Record<string, JsonValue>): Response {
    const [, collection, id, part, partId] = url.pathname.split("/");
    if (method === "GET" && collection === "board" && !id) {
      return list([...this.boards.values()].map((copy) => this.sent(copy.board)), url);
    }
    if (method === "GET" && collection === "gadgetInstance") {
      const boardId = url.searchParams.get("board.id");
      return list(this.boards.get(boardId ?? "")?.gadgets ?? [], url);
    }
    if (method === "POST" && collection === "board" && !id) {
      const boardId = body.id as string;
      const existing = this.boards.get(boardId);
      if (existing) {
        return json(200, this.sent(existing.board), existing.board.version);
      }
      const { id: _id, rows, ...details } = body;
      const created = CHANGE_KINDS.createBoard.apply(undefined, { details: details as never, rows: rows as never }, boardId);
      return json(201, this.sent(this.save({ ...created, board: { ...created.board, version: 0 } }).board), 1);
    }
    if (method === "POST" && collection === "gadgetInstance") {
      const boardId = (body.board as { id: string }).id;
      const copy = this.boards.get(boardId);
      if (!copy) return problem(404, "resource-not-found", "No board");
      if (copy.gadgets.some((gadget) => gadget.id === body.id)) return json(200, {}, copy.board.version);
      const stale = this.stale(copy, ifMatch);
      if (stale) return stale;
      const gadget = { id: body.id, type: body["@type"], title: body.title, rowId: (body.row as { id: string }).id, column: body.column, order: body.order, properties: body.properties };
      return json(201, {}, this.save(CHANGE_KINDS.placeGadget.apply(copy, { gadget: gadget as never }, boardId)).board.version);
    }
    const boardId = collection === "board" ? id! : this.boardHolding(id!);
    const copy = this.boards.get(boardId);
    if (!copy) {
      return problem(404, "resource-not-found", "No such resource");
    }
    if (method === "GET") {
      return json(200, this.sent(copy.board), copy.board.version);
    }
    if (collection === "board" && part === "row" && method === "POST" && copy.board.rows.some((row) => row.id === body.id)) {
      return json(200, {}, copy.board.version);
    }
    const stale = this.stale(copy, ifMatch);
    if (stale) {
      return stale;
    }
    if (collection === "board" && part && part in LIFECYCLE && method === "POST") {
      const [from, to] = LIFECYCLE[part]!;
      if (copy.board.state !== from) {
        return problem(409, "transition-not-allowed", `A ${copy.board.state} board cannot ${part}.`);
      }
      return json(200, this.sent(this.save({ ...copy, board: { ...copy.board, state: to } }).board), copy.board.version + 1);
    }
    if (this.offersLinks && !EDITABLE.has(copy.board.state) && !(collection === "board" && !part && method === "DELETE")) {
      return problem(409, "board-read-only", `The board is ${copy.board.state}, so its details, rows, and gadgets cannot change.`);
    }
    if (collection === "board" && !part && method === "PATCH") {
      const patched = applyPatch(copy.board as unknown as JsonValue, body as unknown as JsonPatchOperation[]) as unknown as BoardResource;
      return json(200, this.sent(this.save({ ...copy, board: patched }).board), copy.board.version + 1);
    }
    if (collection === "board" && !part && method === "DELETE") {
      this.boards.delete(boardId);
      return new Response(null, { status: 204 });
    }
    if (collection === "board" && part === "row" && method === "POST") {
      return json(201, {}, this.save(CHANGE_KINDS.addRow.apply(copy, { rowId: body.id as string, structure: body.structure as string }, boardId)).board.version);
    }
    if (collection === "board" && part === "row" && method === "PATCH") {
      const { path, value } = (body as unknown as { path: string; value: string }[])[0]!;
      if (path === "/contentWidth") {
        return json(200, {}, this.save(CHANGE_KINDS.changeRowWidth.apply(copy, { rowId: partId!, contentWidth: value }, boardId)).board.version);
      }
      return json(200, {}, this.save(CHANGE_KINDS.changeRowLayout.apply(copy, { rowId: partId!, structure: value }, boardId)).board.version);
    }
    if (collection === "board" && part === "row" && method === "DELETE") {
      return json(204, undefined, this.save(CHANGE_KINDS.removeRow.apply(copy, { rowId: partId! })).board.version);
    }
    if (collection === "gadgetInstance" && method === "PATCH") {
      const current = copy.gadgets.find((gadget) => gadget.id === id)!;
      const patched = applyPatch({ ...current } as unknown as JsonValue, body as unknown as JsonPatchOperation[]) as Record<string, JsonValue>;
      const change = { title: patched.title, properties: patched.properties, rowId: (patched.row as { id: string }).id, column: patched.column, order: patched.order };
      return json(200, {}, this.save(CHANGE_KINDS.changeGadget.apply(copy, { gadgetId: id!, change: change as never }, boardId)).board.version);
    }
    if (collection === "gadgetInstance" && method === "DELETE") {
      return json(204, undefined, this.save(CHANGE_KINDS.removeGadget.apply(copy, { gadgetId: id! })).board.version);
    }
    return problem(405, "method-not-allowed", `${method} ${url.pathname}`);
  }

  private boardHolding(gadgetId: string): string {
    return [...this.boards.values()].find((copy) => copy.gadgets.some((gadget) => gadget.id === gadgetId))?.board.id ?? "";
  }

  private stale(copy: BoardCopy, ifMatch: string | undefined): Response | undefined {
    if (ifMatch !== undefined && ifMatch !== `"${copy.board.version}"`) {
      return problem(412, "board-version-conflict", `Board '${copy.board.id}' is at version ${copy.board.version}.`, {
        current: { href: `/board/${copy.board.id}` },
      });
    }
    return undefined;
  }

  /** Stores the board at its next version, as every accepted change does. */
  private save(copy: BoardCopy): BoardCopy {
    const version = copy.board.version + 1;
    const saved = { ...copy, board: { ...copy.board, version }, version };
    this.boards.set(copy.board.id, saved);
    return saved;
  }
}

/** The backend's board lifecycle, as this fake needs it: each transition's state before and after. */
const LIFECYCLE: Readonly<Record<string, readonly [string, string]>> = {
  publish: ["DRAFT", "PUBLISHED"],
  discard: ["DRAFT", "ARCHIVED"],
  lock: ["PUBLISHED", "LOCKED"],
  unlock: ["LOCKED", "PUBLISHED"],
  archive: ["PUBLISHED", "ARCHIVED"],
};
const EDITABLE = new Set(["DRAFT", "PUBLISHED"]);

function json(status: number, body: unknown, version: number): Response {
  return new Response(status === 204 ? null : JSON.stringify(body), { status, headers: { ETag: `"${version}"`, "Content-Type": "application/json" } });
}

function list(items: readonly unknown[], url: URL): Response {
  const offset = Number(url.searchParams.get("offset") ?? 0);
  const limit = Number(url.searchParams.get("limit") ?? 20);
  return new Response(JSON.stringify(items.slice(offset, offset + limit)), { headers: { "X-Total-Count": String(items.length) } });
}

function problem(status: number, slug: string, detail: string, links: Problem["_links"] = {}): Response {
  const body: Problem = { type: PROBLEM_TYPE_BASE + slug, title: slug, status, detail, _links: { help: { href: `/help/problems/${slug}` }, ...links } };
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/problem+json" } });
}
