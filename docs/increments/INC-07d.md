# INC-07d: MCP App gadgets in the React and Angular boards

Spec: [`.work/specs/SPEC-INC-07.md`](../../.work/specs/SPEC-INC-07.md), the INC-07d section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/07d-app-gadgets-hosts`, from 07c (PR #49).

## 1. Goal and vision link

The server's half of an MCP App gadget (07c) reaches the person: both hosts draw the service's own view inside the
gadget's card, give it the gadget's data, and hold everything it sends to its capability's trust level, as
[ADR-0030](../adr/0030-mcp-app-trust-model.md) describes. Serves **consolidation**: a service brings its own
interface to any Armature host with no host release.

## 2. What was built

| Piece | Contents |
| --- | --- |
| Core client | `McpAppGadgetClient` reads the app through the data's `arm:app` link and calls a tool through `arm:app-tool`, refusing at once when the app offers no such link. `appLinkOf` finds the link; `toolResultFrom` turns the gadget's data into the tool result a view expects |
| Message validation | `checkViewMessage` refuses anything that is not a JSON-RPC 2.0 object, is larger than 256 KB, or names a method outside the app's `allowedMethods`; responses to the host's own requests always pass. `ValidatingTransport` puts that check in front of any transport, answers a refused request with a JSON-RPC error, drops a refused notification, and tells the host |
| `mountMcpAppGadget` | Shows the view through `srcdoc` in an iframe with `sandbox="allow-scripts"` only, connects the official ext-apps `AppBridge` with no MCP client in the browser, sends the data as tool input and result after the handshake and again on each `update`, routes `tools/call` to the server and `ui/open-link` to links on the allowed origins only when the level allows each, and sizes the frame from the view's size notices |
| `HostSync.session()` | The session's base address, headers, and fetch for a client a host builds itself, so the app client is not part of every host's first bundle |
| Hosts | `McpAppGadget` in both gadget registries: the host's own card and header (commands and help as for any gadget), the view below, and a line in the card when the view asks for something it may not do |
| Conformance | *An MCP App gadget draws its view and is held to its trust level*, run on both hosts for an untrusted and a trusted app (`tests/mcp-apps.spec.ts`, `support/app-stub.ts`) |
| Docs | Gadget help page *App* (`docs/help/gadgets/mcp-app.md`), sequence *MCP App gadget* |

## 3. Diagrams changed

Sequence [MCP App gadget](../architecture/sequences/mcp-app-gadget-render.svg) (new).

## 4. Decisions

- **The trust level is read, not computed, in the browser.** Core goes by the `allowedMethods` the server sends with
  the app rather than its own table of levels, so the browser and `CapabilityApps` cannot disagree; the server still
  checks every tool call again.
- **`mountMcpApp` stays for the agent panel.** The panel's viewer keeps its own path for now; moving it onto
  `mountMcpAppGadget` belongs with the assistant's work in INC-08.

## 5. Evidence

- Core: 148 tests pass, among them `app-gadget.test.ts` (the link and result helpers, message checks by shape,
  size, and method, and the transport answering a refused request and dropping a refused notice). The TypeScript
  pattern catalog is up to date.
- The React host builds with the new gadget; the Angular host compiles it (its bundle size is checked in CI with the
  locked dependencies, which a local install without the lock file does not match).
- The conformance scenario runs in CI on both hosts; no browser can be downloaded in the environment that wrote it.

## 6. Not done and why

- **Links a trusted view opens** are checked against the allowed origins in core, but no scenario opens one yet.
- **The agent panel's viewer** is unchanged (section 4).

## 7. Next part's entry criteria

07e (docs pass and the INC-07 summary) starts from this merge with every check green.
