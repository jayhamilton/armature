# INC-07c: MCP App gadgets on the server

Spec: [`.work/specs/SPEC-INC-07.md`](../../.work/specs/SPEC-INC-07.md), the INC-07c section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/07c-app-gadgets`, from 07b (PR #48).

## 1. Goal and vision link

A capability's MCP App becomes a gadget type: the service's own view of one of its tools, placed on a board like any
gadget, with the tool's result as its data. This part is the server's half: the type, the data, the view with its
content security policy, and the view's tool calls held to the capability's trust level. The hosts draw it in 07d.
Serves **consolidation**: a service brings its own interface, not only its data, with no Armature release.

## 2. What was built

| Piece | Contents |
| --- | --- |
| App gadget types | A gadget contribution with `app` becomes a library entry drawn by `McpAppGadget` (a base the library never lists alone, `gadgets/mcp-app-gadget.json`), whose data source is the app's tool through `McpToolSource`, polled every 60 seconds and marked `app`. Outage map's two lines give `ShowOutageMapApp` |
| `arm:app` | A drawn gadget's data offers `arm:app` (a second `GadgetDataLinks` contributor beside commands). `GET /gadgetInstance/{id}/app` answers `McpApp`: the view's HTML with a content security policy first (after a leading doctype, before anything the view wrote), the trust level, the origins the view may reach, the JSON-RPC methods a host should pass on, and `arm:app-tool` when the view may call tools. The resource is found from the tool's own `_meta.ui.resourceUri` each time, so a service that moves its view needs no new manifest |
| Origin allowlist | None for `untrusted`; otherwise the origins both the resource's `_meta.ui.csp` and the manifest's `app.origins` name |
| `arm:app-tool` | `POST /gadgetInstance/{id}/app/tool` with `{ name, arguments }`: refused with `app-tool-not-allowed` (403) when untrusted, for another server's tool, for a tool the manifest's filter leaves out, and for a tool that changes things unless trusted; a trusted write needs `board:edit`. Answers the MCP `CallToolResult`, for the host to hand the view |
| ADR-0030 | *MCP Apps run in a sandbox whose limits the capability's trust level sets*: the sandbox, the policy, the allowlist, the levels, message validation, and server enforcement |
| Docs | Problem `app-tool-not-allowed`, relations `app` and `app-tool` with their pages and catalog rows, the C4 capabilities view (now also `McpToolSource`, `CapabilityTools`, and `CapabilityApps`) |

## 3. Diagrams changed

C4 [capabilities](../architecture/c4/capabilities.svg).

## 4. Decisions

Spec decisions 3, 7, and 8 are carried out (ADR-0030). Worth revisiting first: **the view's HTML goes to the browser
through Armature, not straight from the service**, so the policy is in place before the browser sees the view and
the service's address never reaches the browser; the cost is one more hop for each load of the view, which the
gadget's data does not pay (it is read once and pushed or polled like any data).

## 5. Evidence

- `McpAppGadgetTest` (real port): `ShowOutageMapApp` is drawn by `McpAppGadget` with the app's tool as its source,
  and `McpAppGadget` alone is not a library type; a placed one reads the outages and offers `arm:app`, whose HTML
  starts with the doctype and a `default-src 'none'` policy with `connect-src 'none'`, no origins, no `tools/call`,
  and no `arm:app-tool`, and a tool call is refused; a `limited` app may call `list_outages` but not
  `report_outage` (it changes things) or `show_outage_map` (its filter leaves it out); a `trusted` app reports an
  outage for the board's owner and may open links.
- `CapabilityAppsTest`: methods by level (no level allows `ui/message`), the allowlist as an intersection, and the
  policy before the view's first script.
- The whole backend suite passes locally apart from the known canvas step.

## 6. Not done and why

- **Nothing draws the view yet:** both hosts in 07d, with the message validation the ADR describes.
- **No `ui/open-link` handling on the server:** opening a link is the host's act (07d); the server only says whether
  the level allows it.

## 7. Next part's entry criteria

07d (MCP App gadgets in both hosts) starts from this merge with every check green.
