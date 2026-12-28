import assert from "node:assert/strict";
import { describe, it } from "node:test";

import type { Transport } from "@modelcontextprotocol/sdk/shared/transport.js";
import type { JSONRPCMessage } from "@modelcontextprotocol/sdk/types.js";

import {
  appLinkOf,
  checkViewMessage,
  isAllowedLink,
  McpAppGadgetClient,
  toolResultFrom,
  ValidatingTransport,
  type McpAppResource,
  type RefusedViewMessage,
} from "./app-gadget.js";

const UNTRUSTED = ["ui/initialize", "ui/notifications/initialized", "ui/notifications/size-changed", "notifications/message", "ping"];

/** A transport that records what the host sends and lets a test play the view. */
class FakeTransport implements Transport {
  onclose?: () => void;
  onerror?: (error: Error) => void;
  onmessage?: (message: JSONRPCMessage) => void;
  readonly sent: JSONRPCMessage[] = [];
  async start() {}
  async send(message: JSONRPCMessage) {
    this.sent.push(message);
  }
  async close() {}
  fromView(message: unknown) {
    this.onmessage?.(message as JSONRPCMessage);
  }
}

function app(overrides: Partial<McpAppResource> = {}): McpAppResource {
  return {
    "@type": "McpApp",
    href: "/gadgetInstance/g1/app",
    capability: "status-map",
    trust: "untrusted",
    server: "status-map",
    tool: "show_status_map",
    resourceUri: "ui://status-map/map.html",
    html: "<p>map</p>",
    csp: "default-src 'none'",
    origins: [],
    allowedMethods: UNTRUSTED,
    ...overrides,
  };
}

describe("checkViewMessage (ADR-0030)", () => {
  it("passes the handshake and responses, and refuses methods the level does not allow", () => {
    assert.deepEqual(checkViewMessage({ jsonrpc: "2.0", id: 1, method: "ui/initialize", params: {} }, UNTRUSTED), { ok: true });
    assert.deepEqual(checkViewMessage({ jsonrpc: "2.0", id: 7, result: {} }, UNTRUSTED), { ok: true });
    const call = checkViewMessage({ jsonrpc: "2.0", id: 2, method: "tools/call", params: { name: "x" } }, UNTRUSTED);
    assert.equal(call.ok, false);
    assert.equal(!call.ok && call.id, 2);
    assert.equal(!call.ok && call.method, "tools/call");
    assert.equal(checkViewMessage({ jsonrpc: "2.0", method: "ui/message", params: {} }, [...UNTRUSTED, "tools/call"]).ok, false);
  });

  it("refuses what is not JSON-RPC 2.0, or too large", () => {
    assert.equal(checkViewMessage("hello", UNTRUSTED).ok, false);
    assert.equal(checkViewMessage({ id: 1, method: "ping" }, UNTRUSTED).ok, false);
    assert.equal(checkViewMessage({ jsonrpc: "2.0" }, UNTRUSTED).ok, false);
    const big = { jsonrpc: "2.0", method: "notifications/message", params: { data: "x".repeat(300_000) } };
    assert.equal(checkViewMessage(big, UNTRUSTED).ok, false);
  });
});

describe("ValidatingTransport", () => {
  it("hands on what is allowed, answers a refused request with an error, and drops a refused notification", async () => {
    const inner = new FakeTransport();
    const refused: RefusedViewMessage[] = [];
    const transport = new ValidatingTransport(inner, UNTRUSTED, (each) => refused.push(each));
    const received: JSONRPCMessage[] = [];
    transport.onmessage = (message) => received.push(message);

    inner.fromView({ jsonrpc: "2.0", id: 1, method: "ui/initialize", params: {} });
    inner.fromView({ jsonrpc: "2.0", id: 2, method: "tools/call", params: { name: "report_incident" } });
    inner.fromView({ jsonrpc: "2.0", method: "ui/message", params: {} });
    await new Promise((resolve) => setImmediate(resolve));

    assert.deepEqual(received.map((message) => (message as { method?: string }).method), ["ui/initialize"]);
    assert.deepEqual(refused.map((each) => each.method), ["tools/call", "ui/message"]);
    assert.equal(inner.sent.length, 1);
    const answer = inner.sent[0] as { id: number; error: { code: number } };
    assert.equal(answer.id, 2);
    assert.equal(answer.error.code, -32601);
  });
});

describe("app gadgets", () => {
  it("finds arm:app and turns data into a tool result", () => {
    assert.equal(appLinkOf({ _links: { "arm:app": { href: "/gadgetInstance/g1/app" } } }), "/gadgetInstance/g1/app");
    assert.equal(appLinkOf({ _links: {} }), undefined);
    const result = toolResultFrom({ incidents: [] });
    assert.deepEqual(result.structuredContent, { incidents: [] });
    assert.deepEqual(result.content, [{ type: "text", text: '{"incidents":[]}' }]);
    assert.equal(toolResultFrom("plain").structuredContent, undefined);
  });

  it("opens only https links on allowed origins", () => {
    assert.equal(isAllowedLink("https://tiles.example.org/a", ["https://tiles.example.org"]), true);
    assert.equal(isAllowedLink("http://tiles.example.org/a", ["http://tiles.example.org"]), false);
    assert.equal(isAllowedLink("https://evil.example.org", ["https://tiles.example.org"]), false);
    assert.equal(isAllowedLink("javascript:alert(1)", ["https://tiles.example.org"]), false);
  });

  it("calls a tool through arm:app-tool, and refuses without asking when the app offers none", async () => {
    const requests: { url: string; method?: string; body?: string }[] = [];
    const client = new McpAppGadgetClient({
      baseUrl: "",
      fetch: (async (url: string, init?: RequestInit) => {
        requests.push({ url, method: init?.method, body: init?.body as string });
        return new Response(JSON.stringify({ content: [], structuredContent: { incidents: [] }, isError: false }), { status: 200 });
      }) as typeof fetch,
    });
    const refused = await client.callTool(app(), "list_incidents", {});
    assert.equal(refused.isError, true);
    assert.equal(requests.length, 0);

    const limited = app({ trust: "limited", _links: { "arm:app-tool": { href: "/gadgetInstance/g1/app/tool" } } });
    const result = await client.callTool(limited, "list_incidents", undefined);
    assert.deepEqual(result.structuredContent, { incidents: [] });
    assert.equal(requests[0]?.url, "/gadgetInstance/g1/app/tool");
    assert.equal(requests[0]?.method, "POST");
    assert.deepEqual(JSON.parse(requests[0]?.body ?? "{}"), { name: "list_incidents", arguments: {} });
  });
});
