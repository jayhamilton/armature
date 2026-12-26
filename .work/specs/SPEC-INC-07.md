# SPEC-INC-07: MCP capabilities and MCP Apps as gadgets

Status: **decided on 2026-12-25 under [ADR-0025](../../docs/adr/0025-increments-proceed-without-approval.md).**
The decisions below were taken as recommended. Started from `08a165e` (INC-06 complete, PR #46).

The plan's INC-07: "Phase 4 MCP client; `McpToolSource` strategy; MCP tools contributed with prefixes and
filters; MCP App `ui://` resources as gadget types with the Phase 5 sandbox, origin allowlist, and message
validation; manifest `trust` levels."

Expected outcome (plan): "Point Armature at an unmodified third party MCP server with a two line manifest and
its tools and app appear." Documentation: ADR on MCP App trust model; sequence *MCP App gadget render*.

## Goal and vision outcome

**Consolidation** (plan, vision). INC-06 made a service a manifest, but every manifest still had to describe
the service by hand, and every contributed gadget was one of Armature's own elements with new defaults. Many
services already describe themselves: an MCP server lists its tools, and an MCP App ships its own view as a
`ui://` resource. After INC-07 an administrator registers a server's address and an id, Armature reads the
rest from the server, its tools reach the assistant and data views, and its app becomes a gadget type that any
board can place, drawn by the service's own code inside a sandbox whose limits the manifest's `trust` level
sets. No Armature code is written for that server, which is the measure.

## Split (decision 1)

| Part | Scope | Demo |
| --- | --- | --- |
| **07a** | MCP servers as capabilities: the `mcpclient` module (Armature as an MCP client over streamable HTTP, through the address allow list); manifest members `mcpServer` (the short form), `trust`, `contributes.mcpServers`, `contributes.tools`; discovery that expands a short manifest from the server (identity, tools, apps); activation that proves each server answers; problem `mcp-server-unavailable`; the demo's own third party server, *Outage map*, written with the MCP SDK alone; `capabilities/outage-map/manifest.json` in two lines | API test: registering `{ "id": "outage-map", "mcpServer": "/demo/mcp/outage-map" }` gives a capability with the server's name, version, three tools, and one app gadget type; a server that does not answer is refused and nothing is stored |
| 07b | MCP tools at work: `McpToolSource` (a data source strategy reading a tool's structured result); contributed tools with prefixes and filters offered to the assistant as the signed in person, writes only at `trust: trusted`; `GET /capability/{id}/tool` | API test: a data view over `list_outages` reads the demo outages; the assistant's tool list holds `outage_map_list_outages` and not the excluded tool |
| 07c | MCP App gadgets on the server: a gadget contribution with `app` instead of `@baseType`, a library entry drawn by `McpAppGadget`, its data read through `McpToolSource`; `GET /gadgetInstance/{id}/app` (the view's HTML with a content security policy from the origin allowlist, the trust level, the methods it may use); `POST /gadgetInstance/{id}/app/tool` for a view's tool calls, checked against the trust level; ADR-0030 *MCP App trust model* | API test: the outage map gadget's app answers its HTML with `default-src 'none'`; an `untrusted` app may call no tool, a `limited` one only read-only included tools |
| 07d | MCP App gadgets in the hosts: core's `McpAppGadgetClient`, a validating transport that refuses messages the trust level does not allow, `mountMcpApp` over Armature's own bridge (no browser MCP client); `McpAppGadget` in React and Angular; conformance scenario; sequence *MCP App gadget render* | Conformance in both hosts: place the outage map gadget, its view draws the outages, and a message it may not send is refused |
| 07e | Docs and report: manifest reference, contribution points, `capabilities/README.md`, the `armature-create-capability` skill's MCP path, `MODEL_INTEGRATION.md` phases 4 and 5 marked done, INC-07 report and summary | (docs only) |

Each part is one branch and pull request (`inc/07a-mcp-servers` and so on), merged on green checks.

## The short manifest (decision 2)

```json
{ "id": "outage-map",
  "mcpServer": "/demo/mcp/outage-map" }
```

`mcpServer` is the server's streamable HTTP address: absolute, with its host in
`armature.datasource.allowed-hosts`, or starting with `/` for this backend. Registering it reads the server and
stores the manifest it expands to, so the Capabilities tab shows what Armature read; registering the two lines
again as an upgrade reads the server again. A short manifest may also carry `trust`, `displayName`, `description`, and `activationEvents`, which
win over what the server says; no other member.

What the server's answers become:

| From the server | In the manifest |
| --- | --- |
| `initialize`: `serverInfo.name` | `publisher` |
| `serverInfo.version` (when a semantic version; else `0.0.0`) | `version` |
| `serverInfo.title`, else `serverInfo.name` | `displayName` |
| `instructions` | `description` |
| (the platform) | `engines.armature`: `^` and the platform's engine version |
| the address | `contributes.mcpServers`: `[{ "id": <capability id>, "name": <displayName>, "url": <address> }]` |
| `tools/list` | `contributes.tools`: `[{ "server": <id> }]` (every tool, default prefix) |
| each tool whose `_meta.ui.resourceUri` names a `ui://` resource | a gadget type `{ "@type": <PascalCase tool name>App, "title": tool title or name, "description", "app": { "server": <id>, "tool": <name> } }` |

## The full manifest's new members (version 1, additive)

```json
{
  "trust": "limited",
  "contributes": {
    "mcpServers": [{ "id": "outage-map", "name": "Outage map", "url": "/demo/mcp/outage-map" }],
    "tools": [{ "server": "outage-map", "prefix": "outage_map", "include": ["list_outages"], "exclude": [] }],
    "dataSources": [{ "id": "outages", "title": "Open outages", "gadgetType": "TableComponent",
      "source": { "@type": "McpToolSource", "server": "outage-map", "tool": "list_outages", "arguments": {},
        "select": "/outages", "updateMode": "poll", "pollSeconds": 60 } }],
    "gadgets": [{ "@type": "OutageMapApp", "title": "Outage map",
      "app": { "server": "outage-map", "tool": "show_outage_map", "arguments": {}, "origins": [] } }]
  }
}
```

The platform's engine version becomes `1.1.0` (manifests using these members say `^1.1.0`; the demo's four
keep `^1.0.0`).

## Trust levels (decision 3)

| `trust` | An app gadget's view may | The assistant gets | Network for the view |
| --- | --- | --- | --- |
| `untrusted` (default) | draw its tool result, resize, log | the capability's included tools that are read only | none |
| `limited` | also call its own server's included read only tools | the same | origins both the resource's `_meta.ui.csp` and the manifest's `app.origins` name |
| `trusted` | also call included tools that change things (needs `board:edit` on the gadget's board), and open https links on allowed origins | also included tools that change things | the same |

A tool is read only when its annotations say `readOnlyHint: true`; an unannotated tool counts as one that
changes things (the MCP default).

## Scope of INC-07a

1. **Module `mcpclient`** (allowed dependencies `datasource`, `patterns`, `problem`): `McpConnections` opens one
   MCP Java SDK `McpSyncClient` per address over `HttpClientStreamableHttpTransport`, initializes it, and keeps it
   until it fails or is closed; `initialize`, `listTools`, `callTool`, `readResource`, with 10 second timeouts.
   The address is checked by the same allow list as REST endpoints (`EndpointClient.allowed`, made public).
   Failures are `McpServerUnavailableException` (problem `mcp-server-unavailable`, 502).
2. **Manifest:** members `mcpServer`, `trust`, `contributes.mcpServers`, `contributes.tools`, and a gadget's `app`
   (schema and validator; `ManifestSchemaTest` keeps the names equal). The validator checks: `trust` is one of the
   three; a short manifest has only its allowed members; server ids are declared and unique; a tool filter's
   `prefix` matches `[A-Za-z][A-Za-z0-9_]*`; `include` and `exclude` are lists of names; a gadget has `@baseType`
   or `app`, not both. 07a stores `app`; 07c draws it.
3. **Discovery** (`McpDiscovery`, capability module): expands a short manifest as above, before validation, so
   the expanded manifest passes the same checks as any other. A server that cannot be read refuses the
   registration with `mcp-server-unavailable`; nothing is stored (decision 4).
4. **Activation:** each of the capability's MCP servers answers `initialize` (beside the endpoints' health paths).
5. **Representation:** `trust`, and a count for `mcpServers` in `contributes` (amended while building 07a: a count of
   tool filters would say "1" for a server with ten tools, so the real tool list waits for 07b's
   `GET /capability/{id}/tool`).
6. **Demo third party server** (decision 5): `demo/OutageMapServer`, built with the MCP SDK's
   `McpServer.sync` on `HttpServletStreamableServerTransportProvider` at `/demo/mcp/outage-map`, using nothing
   of Armature. Tools: `list_outages` (read only, structured output), `show_outage_map` (read only, an MCP App
   with `ui://outage-map/map.html`), `report_outage` (changes things). The outages follow the demo scenario
   (Fiber's outage appears when the scenario moves to `OUTAGE`). `capabilities/outage-map/manifest.json` is the
   two line manifest; the demo registers it at startup, and logs and skips it when the server cannot be read
   (tests without a real port).
7. **Docs:** problem page `mcp-server-unavailable`; `backend/http/mcp-capabilities.http` (a walkthrough against a
   running server, as `demo-services.http` is, because Armature reaches the MCP server over HTTP); the manifest
   reference; the C4 capabilities view; module diagrams.

## Scope of INC-07b

1. **`McpToolSource`** (capability module, a `DataSourceStrategy`): `{ "@type": "McpToolSource", "server",
   "tool", "arguments" }`, where `server` is an MCP server id of the capability that contributes the source (the
   source carries `capability`, as every contributed source does). It calls the tool and returns
   `structuredContent`, or the first text content parsed as JSON; an `isError` result is
   `data-source-unavailable`. Shaping (`select`, `map`) and `updateMode` `poll` and `none` work as for any source.
2. **Contributed tools** (decision 6): agent port `ContributedToolProvider` gives the turn's extra tool callbacks
   for the signed in person; the capability module implements it from live capabilities' `contributes.tools`:
   names `<prefix>_<tool>` (prefix default: the capability id with `-` as `_`), `include` and `exclude` applied,
   writes only at `trust: trusted`. Calling one activates the capability (`onTool:`) and calls the server. The
   system prompt lists them.
3. **`GET /capability/{id}/tool`:** each tool the server lists, with its prefixed name, title, description,
   whether it is read only, and whether the assistant is offered it (and why not).

## Scope of INC-07c

1. **App gadget types:** a gadget contribution with `app` becomes a library entry with `componentType`
   `McpAppGadget` and a data source `{ "@type": "McpToolSource", "server", "tool", "arguments", "app": true }`, so
   its tool result arrives through `/gadgetInstance/{id}/data` like any gadget's data (decision 7).
2. **`GET /gadgetInstance/{id}/app`:** `{ @type: "McpApp", capability, trust, tool, resourceUri, html, csp,
   allowedMethods, _links }` for anyone who may read the board. `html` is the resource's text with a
   `Content-Security-Policy` meta element put first in its head (decision 8); `arm:app-tool` when the trust
   level allows tool calls.
3. **`POST /gadgetInstance/{id}/app/tool`:** `{ name, arguments }`, the name as the server knows it. Allowed only
   for a tool of the app's own server that the capability's tool filter includes and the trust level allows;
   otherwise `app-tool-not-allowed` (403). Writes need `board:edit`.
4. **ADR-0030 MCP App trust model.**

## Scope of INC-07d

1. **Core:** `McpAppGadgetClient` (`read(appHref)`, `callTool`), `checkViewMessage` (methods from the server's
   `allowedMethods`, JSON-RPC shape, a size limit), `ValidatingTransport` wrapping `PostMessageTransport`, and a new
   `mountMcpAppGadget` taking handlers instead of a browser MCP client. As built: `mountMcpApp` stays as it was for
   the agent panel's viewer, which INC-08 may move onto the same path; the trust level comes from the server's
   answer, so core has no table of its own to drift from `CapabilityApps`.
2. **Hosts:** `McpAppGadget` in both hosts' gadget registries: reads the app and the gadget's data, mounts the
   view in an iframe with `sandbox="allow-scripts"`, sends the data as the tool result, and again when it
   changes.
3. **Conformance:** *an MCP App gadget draws its view and is held to its trust level*, in both hosts.
4. **Sequence** *MCP App gadget render*.

## Out of scope

- MCP servers that need credentials or OAuth (a later increment, with the endpoint credential store).
- `resources/updated` push for MCP sources (polling only).
- MCP prompts, sampling, and elicitation from contributed servers.
- `stdio` servers: Armature reaches servers over HTTP only.
- A view sending messages to the assistant (`ui/message`) or updating its context: refused at every level.

## Decisions taken

1. **Five parts,** in the order servers, tools, app gadgets on the server, app gadgets in the hosts, docs, so
   each merge leaves everything working and each is about 1,500 changed lines or fewer.
2. **The two line manifest is a short form expanded from the server.** The plan asks for a two line manifest;
   everything else a manifest needs is already in the server's `initialize` and `tools/list` answers. Expanding
   it before validation means one validator and one manifest shape behind the registry; storing the short
   form as the registered document means an upgrade reads the server again.
3. **Three trust levels, default `untrusted`.** The plan maps VS Code's untrusted workspaces to `trust`. A
   registered manifest is already an administrator's act, so the level is declared in the manifest and shown on
   the Capabilities tab, where the same administrator can see it. The safe default means a two line manifest
   gets a view that can only draw.
4. **Discovery is part of registering, not a stored state.** `DISCOVERED` and `VALIDATED` still pass in one
   call (SPEC-INC-06, decision 5): a server that cannot be read refuses the registration, so no capability is
   stored half known. The report says so.
9. **The platform's engine version becomes 1.1.0.** The new members are additive, so every `^1.0.0` manifest still
   registers; a manifest that uses them says `^1.1.0` and is refused by an older Armature rather than half read.
5. **The demo's third party server runs inside the backend, written only with the MCP SDK,** as the demo's REST
   services run under `/demo`: the demo stays one command, and tests reach it on a real port. It imports nothing
   of Armature, which is what "unmodified third party" needs to mean.
6. **Contributed tools are offered per turn, filtered, prefixed, and run as the signed in person.** The plan's
   Phase 4 named Spring AI's MCP client starter; it is not added, because the MCP Java SDK already on the
   classpath has the client, and the starter connects at startup from properties, not from manifests registered
   while Armature runs.
7. **An app gadget's data is an ordinary data source.** The view's tool result is read through `McpToolSource`
   and `/gadgetInstance/{id}/data`, so polling, the capability guard, activation on first read, and the event
   stream work for apps with no new path.
8. **The server writes the content security policy into the view's HTML,** and the host keeps the single iframe
   with `sandbox="allow-scripts"` and no `allow-same-origin` (opaque origin, no popups, no top navigation). The
   reference double iframe exists to give a view a real origin of its own; Armature grants no view an origin,
   so one sandboxed frame with the policy is the same isolation with less to get wrong.
