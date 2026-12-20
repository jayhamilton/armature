import type { JsonPatchOperation } from "../json-patch/json-patch.js";
import { ProblemError, readProblem } from "../problem/problem.js";
import type { BoardResource, GadgetInstanceResource } from "./board-resources.js";

/** How a request is signed in: a bearer token, or the browser session plus its CSRF token. */
export interface Credentials {
  /** Headers to add to every request, for example `Authorization` or `X-XSRF-TOKEN`. */
  headers(method: string): Record<string, string>;
}

export interface BoardApiOptions {
  /** Where the backend is, for example `""` behind a dev server proxy or `http://localhost:8080`. */
  readonly baseUrl: string;
  readonly credentials?: Credentials;
  /** `include` sends the session cookie to another origin; the default `same-origin` suits a proxy. */
  readonly cookies?: RequestCredentials;
  readonly fetch?: typeof fetch;
}

/** A request the sync engine queues and sends later: everything needed to send it again. */
export interface ChangeRequest {
  readonly method: "POST" | "PATCH" | "DELETE";
  readonly path: string;
  readonly contentType?: "application/json" | "application/json-patch+json" | "application/merge-patch+json";
  readonly body?: unknown;
}

/** A response's body and the board version its `ETag` names. */
export interface Versioned<T> {
  readonly body: T;
  readonly version: number | undefined;
}

/** The most a TMF 630 list returns in one page (the backend's limit). */
const PAGE = 100;

/**
 * The board resources over HTTP: reading boards and gadget instances, and sending the changes the
 * outbox holds. Any error response becomes a {@link ProblemError}; a network failure is the
 * `TypeError` `fetch` throws, which the sync engine reads as offline.
 */
export class BoardApi {
  private readonly fetch: typeof fetch;

  constructor(private readonly options: BoardApiOptions) {
    this.fetch = options.fetch ?? globalThis.fetch.bind(globalThis);
  }

  async boards(): Promise<BoardResource[]> {
    return this.all<BoardResource>("/board");
  }

  async board(id: string): Promise<Versioned<BoardResource>> {
    return this.send<BoardResource>("GET", `/board/${encodeURIComponent(id)}`);
  }

  async gadgetInstances(boardId: string): Promise<GadgetInstanceResource[]> {
    return this.all<GadgetInstanceResource>(`/gadgetInstance?board.id=${encodeURIComponent(boardId)}`);
  }

  /** Sends a queued change with `If-Match` on the board version it was made against, if any. */
  async change(request: ChangeRequest, version: number | undefined): Promise<Versioned<unknown>> {
    const headers: Record<string, string> = {};
    if (version !== undefined) {
      headers["If-Match"] = `"${version}"`;
    }
    if (request.contentType) {
      headers["Content-Type"] = request.contentType;
    }
    return this.send(request.method, request.path, headers, request.body);
  }

  private async all<T>(path: string): Promise<T[]> {
    const items: T[] = [];
    for (let offset = 0; ; offset += PAGE) {
      const separator = path.includes("?") ? "&" : "?";
      const response = await this.request("GET", `${path}${separator}offset=${offset}&limit=${PAGE}`);
      const page = (await response.json()) as T[];
      items.push(...page);
      const total = Number(response.headers.get("X-Total-Count") ?? items.length);
      if (page.length === 0 || items.length >= total) {
        return items;
      }
    }
  }

  private async send<T>(method: string, path: string, headers: Record<string, string> = {}, body?: unknown): Promise<Versioned<T>> {
    const response = await this.request(method, path, headers, body);
    const text = await response.text();
    return { body: (text ? JSON.parse(text) : undefined) as T, version: parseVersion(response.headers.get("ETag")) };
  }

  private async request(method: string, path: string, headers: Record<string, string> = {}, body?: unknown): Promise<Response> {
    const response = await this.fetch(this.options.baseUrl + path, {
      method,
      headers: { Accept: "application/json", ...this.options.credentials?.headers(method), ...headers },
      ...(body === undefined ? {} : { body: JSON.stringify(body) }),
      credentials: this.options.cookies ?? "same-origin",
    });
    if (!response.ok) {
      throw new ProblemError(await readProblem(response));
    }
    return response;
  }
}

/** `"7"` is version 7; a weak or missing tag names no version. */
export function parseVersion(etag: string | null): number | undefined {
  const match = etag?.match(/^"(\d+)"$/);
  return match ? Number(match[1]) : undefined;
}

/** JSON Patch for the board details given, as `add` (which replaces a member that exists). */
export function detailsPatch(details: Readonly<Record<string, string | undefined>>): JsonPatchOperation[] {
  return Object.entries(details)
    .filter((entry): entry is [string, string] => entry[1] !== undefined)
    .map(([member, value]) => ({ op: "add", path: `/${member}`, value }));
}
