import type { Page, Route } from '@playwright/test';

/**
 * A view written the way a third party might (SEP-1865): it initializes with the host, draws the tool result it
 * is sent, then asks the host to call `report_incident` and writes down how that went. The host may refuse the call
 * for the app's trust level (ADR-0030); either way the view says what it got back.
 */
const VIEW = `<!DOCTYPE html><html><body>
<p id="summary">Waiting</p><p id="report">Not reported</p>
<script>
  let nextId = 1; const pending = new Map();
  const send = (m) => window.parent.postMessage(m, "*");
  const request = (method, params) => { const id = nextId++; send({ jsonrpc: "2.0", id, method, params });
    return new Promise((resolve) => pending.set(id, resolve)); };
  let asked = false;
  window.addEventListener("message", (event) => {
    const m = event.data; if (!m || m.jsonrpc !== "2.0") return;
    if (m.id !== undefined && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); return; }
    if (m.method === "ui/notifications/tool-result") {
      document.getElementById("summary").textContent = (m.params.structuredContent || {}).summary || "No summary";
      if (asked) return; asked = true;
      request("tools/call", { name: "report_incident", arguments: { area: "North" } }).then((answer) => {
        document.getElementById("report").textContent = answer.error ? "Refused"
          : "Reported " + ((answer.result.structuredContent || {}).ticket || "nothing");
      });
    } else if (m.method === "ping" && m.id !== undefined) send({ jsonrpc: "2.0", id: m.id, result: {} });
  });
  request("ui/initialize", { protocolVersion: "2026-01-26", appInfo: { name: "status-map", version: "1.0.0" }, appCapabilities: {} })
    .then(() => send({ jsonrpc: "2.0", method: "ui/notifications/initialized", params: {} }));
</script></body></html>`;

/**
 * The stand in for a capability whose MCP App draws a gadget (INC-07d): `/gadgetType` lists the Status map type,
 * `/gadgetInstance/{id}/app` answers the view with the methods its trust level allows, and its `arm:app-tool`
 * link, offered from `limited` up as CapabilityApps offers it, records the tool calls the view makes. The backend's side is
 * tested in CapabilityAppsTest and McpAppGadgetTest.
 */
export class AppStub {
  trust: 'untrusted' | 'limited' | 'trusted' = 'untrusted';
  /** The view's HTML: this file's own, or another, such as the demo Status map's (STATUS_MAP_VIEW). */
  view = VIEW;
  readonly toolCalls: unknown[] = [];

  /** The `arm:app` link a gadget's data carries when an app draws it. */
  static appLink(gadgetId: string) {
    return { 'arm:app': { href: `/gadgetInstance/${gadgetId}/app`, title: 'The app that draws this gadget' } };
  }

  async serve(page: Page): Promise<void> {
    await page.context().route(/\/gadgetType(\?.*)?$/, (route: Route) =>
      route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify([STATUS_MAP]) })
    );
    await page.context().route(/\/gadgetInstance\/[^/]+\/app(\/tool)?$/, (route: Route) => {
      const path = new URL(route.request().url()).pathname;
      if (route.request().method() === 'POST') {
        this.toolCalls.push(route.request().postDataJSON());
        return route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({ content: [{ type: 'text', text: 'TT-9' }], structuredContent: { ticket: 'TT-9' } }),
        });
      }
      const mayCallTools = this.trust !== 'untrusted';
      const allowedMethods = ['ui/initialize', 'ui/notifications/initialized', 'ui/notifications/size-changed', 'notifications/message', 'ping'];
      if (mayCallTools) allowedMethods.push('tools/call');
      if (this.trust === 'trusted') allowedMethods.push('ui/open-link');
      return route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          '@type': 'McpApp',
          href: path,
          capability: 'status-map',
          trust: this.trust,
          server: 'status-map',
          tool: 'show_status_map',
          resourceUri: 'ui://status-map/map.html',
          html: this.view,
          csp: "default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'",
          origins: [],
          allowedMethods,
          _links: { self: { href: path }, ...(mayCallTools ? { 'arm:app-tool': { href: `${path}/tool` } } : {}) },
        }),
      });
    });
  }
}

const STATUS_MAP = {
  id: 'ShowStatusMapApp',
  href: '/gadgetType/ShowStatusMapApp',
  '@type': 'GadgetType',
  componentType: 'McpAppGadget',
  type: 'ShowStatusMapApp',
  capability: 'status-map',
  title: 'Status map',
  subtitle: 'Drawn by the status map service',
  description: 'Shows open incidents on a map, drawn by the status map service itself.',
  icon: 'map',
  tags: [],
  actions: [{ name: 'add' }],
  propertyPages: [],
  dataSource: { '@type': 'McpToolSource', capability: 'status-map', server: 'status-map', tool: 'show_status_map', app: true, updateMode: 'poll' },
};
