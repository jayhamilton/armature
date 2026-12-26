import type { Transport, TransportSendOptions } from "@modelcontextprotocol/sdk/shared/transport.js";
import type { JSONRPCMessage } from "@modelcontextprotocol/sdk/types.js";

import { ProblemError, readProblem } from "../problem/problem.js";

/**
 * A gadget drawn by a capability's own MCP App, as `GET /gadgetInstance/{id}/app` answers it (SPEC-INC-07, 07c):
 * the view's HTML with the server's content security policy already first, the capability's trust level, and the
 * JSON-RPC methods the view may send (ADR-0030).
 */
export interface McpAppResource {
  readonly "@type": "McpApp";
  readonly href: string;
  readonly capability: string;
  readonly trust: "untrusted" | "limited" | "trusted";
  readonly server: string;
  readonly tool: string;
  readonly resourceUri: string;
  readonly html: string;
  readonly csp: string;
  readonly origins: readonly string[];
  readonly allowedMethods: readonly string[];
  /** `arm:app-tool` when the view may call tools. */
  readonly _links?: Readonly<Record<string, { readonly href: string; readonly title?: string } | undefined>>;
}

/** An MCP `CallToolResult`, as the server answers a view's tool call and the view expects it. */
export interface McpCallToolResult {
  readonly content: readonly unknown[];
  readonly structuredContent?: unknown;
  readonly isError?: boolean;
}

/** The largest message a view may send, in characters of JSON. */
export const MAX_VIEW_MESSAGE = 256 * 1024;

/** The `arm:app` link on a gadget's data, when an MCP App draws the gadget. */
export function appLinkOf(resource: { readonly _links?: Readonly<Record<string, unknown>> } | undefined): string | undefined {
  const link = resource?._links?.["arm:app"] as { href?: unknown } | undefined;
  return typeof link?.href === "string" ? link.href : undefined;
}

/** A gadget's data as the tool result its view expects: the value as structured content and as JSON text. */
export function toolResultFrom(value: unknown): McpCallToolResult {
  return {
    content: [{ type: "text", text: value === undefined ? "" : JSON.stringify(value) }],
    structuredContent: value === undefined || value === null || typeof value !== "object" ? undefined : value,
  };
}

/** An https link on one of the app's allowed origins: the only links a trusted app may open. */
export function isAllowedLink(url: string, origins: readonly string[]): boolean {
  try {
    const parsed = new URL(url);
    return parsed.protocol === "https:" && origins.includes(parsed.origin);
  } catch {
    return false;
  }
}

/** Why a view's message was refused, or that it may pass. */
export type ViewMessageCheck =
  | { readonly ok: true }
  | { readonly ok: false; readonly reason: string; readonly id?: string | number; readonly method?: string };

/**
 * Checks one message from a view before the host acts on it (ADR-0030, message validation): a JSON-RPC 2.0
 * object, no larger than {@link MAX_VIEW_MESSAGE}, and, for a request or notification, a method in `allowed`.
 * Responses to the host's own requests (no method, an id, and a result or error) always pass.
 */
export function checkViewMessage(message: unknown, allowed: readonly string[], maxSize = MAX_VIEW_MESSAGE): ViewMessageCheck {
  if (typeof message !== "object" || message === null || Array.isArray(message)) {
    return { ok: false, reason: "not a JSON-RPC message" };
  }
  const record = message as Record<string, unknown>;
  const id = typeof record["id"] === "string" || typeof record["id"] === "number" ? (record["id"] as string | number) : undefined;
  if (record["jsonrpc"] !== "2.0") {
    return { ok: false, reason: "not JSON-RPC 2.0", id };
  }
  let size: number;
  try {
    size = JSON.stringify(message).length;
  } catch {
    return { ok: false, reason: "not serializable", id };
  }
  if (size > maxSize) {
    return { ok: false, reason: `larger than ${maxSize} characters`, id };
  }
  const method = record["method"];
  if (method === undefined) {
    return id !== undefined && ("result" in record || "error" in record) ? { ok: true } : { ok: false, reason: "neither a request nor a response", id };
  }
  if (typeof method !== "string") {
    return { ok: false, reason: "a method that is not text", id };
  }
  if (!allowed.includes(method)) {
    return { ok: false, reason: `the method ${method} is not allowed for this app`, id, method };
  }
  return { ok: true };
}

/** What a refused message looked like, for the host to show or log. */
export interface RefusedViewMessage {
  readonly reason: string;
  readonly method?: string;
}

/**
 * A transport between a host and a view that refuses what the view may not send (ADR-0030): every message from the
 * view goes through {@link checkViewMessage} first; a refused request is answered with a JSON-RPC error and a
 * refused notification is dropped, so the bridge above never sees either. Messages from the host pass unchanged.
 * It wraps any transport, such as the ext-apps `PostMessageTransport`, without changing it or the bridge.
 */
export class ValidatingTransport implements Transport {
  onclose?: () => void;
  onerror?: (error: Error) => void;
  onmessage?: (message: JSONRPCMessage) => void;

  constructor(
    private readonly inner: Transport,
    private readonly allowed: readonly string[],
    private readonly onRefused?: (refused: RefusedViewMessage) => void,
  ) {
    inner.onclose = () => this.onclose?.();
    inner.onerror = (error) => this.onerror?.(error);
    inner.onmessage = (message) => this.receive(message);
  }

  start(): Promise<void> {
    return this.inner.start();
  }

  send(message: JSONRPCMessage, options?: TransportSendOptions): Promise<void> {
    return this.inner.send(message, options);
  }

  close(): Promise<void> {
    return this.inner.close();
  }

  private receive(message: JSONRPCMessage): void {
    const check = checkViewMessage(message, this.allowed);
    if (check.ok) {
      this.onmessage?.(message);
      return;
    }
    this.onRefused?.({ reason: check.reason, method: check.method });
    if (check.id !== undefined && check.method !== undefined) {
      void this.inner
        .send({ jsonrpc: "2.0", id: check.id, error: { code: -32601, message: `Armature refused this request: ${check.reason}.` } })
        .catch(() => undefined);
    }
  }
}

export interface McpAppGadgetClientOptions {
  /** Where the backend is; `""` behind the host's own proxy. */
  readonly baseUrl: string;
  readonly headers?: (method: string) => Record<string, string>;
  readonly fetch?: typeof fetch;
}

/**
 * Reads a gadget's MCP App and calls tools for its view, as the signed in person, through the links the server
 * offers (`arm:app`, `arm:app-tool`).
 *
 * @throws ProblemError for a refusal, such as `app-tool-not-allowed` or `capability-unavailable`
 */
export class McpAppGadgetClient {
  constructor(private readonly options: McpAppGadgetClientOptions) {}

  /** The app, by the `arm:app` link on the gadget's data. */
  async read(appHref: string): Promise<McpAppResource> {
    return this.send<McpAppResource>("GET", appHref);
  }

  /** Calls a tool for the view through the app's `arm:app-tool` link; refused when the app offers none. */
  async callTool(app: McpAppResource, name: string, args: Record<string, unknown> | undefined): Promise<McpCallToolResult> {
    const href = app._links?.["arm:app-tool"]?.href;
    if (!href) {
      return { content: [{ type: "text", text: "This app may not call tools." }], isError: true };
    }
    return this.send<McpCallToolResult>("POST", href, { name, arguments: args ?? {} });
  }

  private async send<T>(method: string, href: string, body?: unknown): Promise<T> {
    const doFetch = this.options.fetch ?? globalThis.fetch.bind(globalThis);
    const response = await doFetch(`${this.options.baseUrl}${href}`, {
      method,
      headers: {
        Accept: "application/json",
        ...(body === undefined ? {} : { "Content-Type": "application/json" }),
        ...this.options.headers?.(method),
      },
      body: body === undefined ? undefined : JSON.stringify(body),
      credentials: "same-origin",
    });
    if (!response.ok) {
      throw new ProblemError(await readProblem(response));
    }
    return (await response.json()) as T;
  }
}
