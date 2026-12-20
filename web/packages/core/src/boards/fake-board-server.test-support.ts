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

  private handle(method: string, url: URL, ifMatch: string | undefined, body: Record<string, JsonValue>): Response {
    const [, collection, id, part, partId] = url.pathname.split("/");
    if (method === "GET" && collection === "board" && !id) {
      return list([...this.boards.values()].map((copy) => copy.board), url);
    }
    if (method === "GET" && collection === "gadgetInstance") {
      const boardId = url.searchParams.get("board.id");
      return list(this.boards.get(boardId ?? "")?.gadgets ?? [], url);
    }
    if (method === "POST" && collection === "board" && !id) {
      const boardId = body.id as string;
      const existing = this.boards.get(boardId);
      if (existing) {
        return json(200, existing.board, existing.board.version);
      }
      const { id: _id, rows, ...details } = body;
      const created = CHANGE_KINDS.createBoard.apply(undefined, { details: details as never, rows: rows as never }, boardId);
      return json(201, this.save({ ...created, board: { ...created.board, version: 0 } }).board, 1);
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
      return json(200, copy.board, copy.board.version);
    }
    if (collection === "board" && part === "row" && method === "POST" && copy.board.rows.some((row) => row.id === body.id)) {
      return json(200, {}, copy.board.version);
    }
    const stale = this.stale(copy, ifMatch);
    if (stale) {
      return stale;
    }
    if (collection === "board" && !part && method === "PATCH") {
      const patched = applyPatch(copy.board as unknown as JsonValue, body as unknown as JsonPatchOperation[]) as unknown as BoardResource;
      return json(200, this.save({ ...copy, board: patched }).board, copy.board.version + 1);
    }
    if (collection === "board" && !part && method === "DELETE") {
      this.boards.delete(boardId);
      return new Response(null, { status: 204 });
    }
    if (collection === "board" && part === "row" && method === "POST") {
      return json(201, {}, this.save(CHANGE_KINDS.addRow.apply(copy, { rowId: body.id as string, structure: body.structure as string }, boardId)).board.version);
    }
    if (collection === "board" && part === "row" && method === "PATCH") {
      const structure = (body as unknown as { value: string }[])[0]!.value;
      return json(200, {}, this.save(CHANGE_KINDS.changeRowLayout.apply(copy, { rowId: partId!, structure }, boardId)).board.version);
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
