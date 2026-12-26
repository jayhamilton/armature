# INC-07e: The MCP path in the guides, and the INC-07 summary

Spec: [`.work/specs/SPEC-INC-07.md`](../../.work/specs/SPEC-INC-07.md), the INC-07e section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/07e-docs-report`, from 07d (PR #50).

## 1. Goal and vision link

The last part of INC-07 makes the MCP path something another team can follow without reading the code: the guides
say how a service that is already an MCP server joins Armature, and the model integration notes say what of phases
4 and 5 is now built. Serves **adding a service is a manifest, not a portal**.

## 2. What was built

| Piece | Contents |
| --- | --- |
| Skill | `armature-create-capability` gains *If the service is an MCP server*: the two lines, the allow list, read only hints, choosing `trust` and origins, and what `mcp-server-unavailable` means |
| Guides | The contribution point catalog's `gadgets` row covers app gadgets; `capabilities/README.md` says what Outage map's tools and app become and what each trust level lets its view do |
| `MODEL_INTEGRATION.md` | Phase 4 and Phase 5 each get a status note: what was built, and where it differs from the original sketch (the MCP Java SDK instead of the Spring AI starter; servers from manifests instead of properties) |

The manifest reference, the C4 capabilities view, ADR-0030, the sequence *MCP App gadget*, and the help pages were
written with the part that needed them (07a to 07d), so this part only fills the gaps between them.

## 3. Diagrams changed

None.

## 4. Decisions

None new. The spec's nine decisions stand as built; the one that changed in building is recorded in the spec's
07d section (core goes by the server's `allowedMethods` rather than a table of its own).

## 5. Evidence

Documentation only: links checked by the user guide build and the docs workflow on the pull request.

## 6. Not done and why

- **No sign in to an MCP server.** A server must answer with no credential. Credentials on an endpoint exist for
  REST (INC-06c); carrying them, or MCP authorization, to a contributed MCP server is not built.
- **No `resources/updated` push.** An app gadget's data is polled every 60 seconds; a server that announces changes
  is not followed yet.
- **A server's new tools or apps arrive on upgrade, not live.** Tools are read when they are listed, but the gadget
  types an app adds are fixed when the manifest is registered or upgraded.
- **Tool choice by the model is not measured.** The plan asks for measured claims, and Steve asked on Dec 21 for no
  tasks that need Ollama for now, so the assistant's use of contributed tools is tested with a fake model only.
- **The assistant panel's MCP App viewer** still uses its own `mountMcpApp`; moving it onto the gadget path is a
  question for INC-08.
- **Carried from INC-06:** the Register button still shows to people who may not register.

## 7. INC-07 summary

A service that is already an MCP server now joins Armature with two lines. Armature reads its name, tools, and MCP
App from the server; its tools become data views and tools the assistant can use; and its app becomes a gadget type
that shows the service's own view on a board, in either host, held to the trust level a Capability Admin chooses.

| Part | PR | What it added |
| --- | --- | --- |
| 07a | #47 | The `mcpclient` module (MCP Java SDK, streamable HTTP); the short manifest expanded from the server; `trust`, `mcpServers`, `tools`, and `app` in the schema and validator; activation checks each server; `mcp-server-unavailable`; the demo's Outage map MCP server and its two line folder |
| 07b | #48 | `McpToolSource`, so a tool is a data view; contributed tools for the assistant through `ContributedToolProvider`, with a prefix per server and filters, read only below `trusted`; `GET /capability/{id}/tool` |
| 07c | #49 | App gadget types drawn by `McpAppGadget`; `arm:app` with the view's HTML behind a content security policy and the methods its trust level allows; `arm:app-tool` checked on the server; `app-tool-not-allowed`; ADR-0030 |
| 07d | #50 | Core's app client, message validation, and `mountMcpAppGadget` over the official `AppBridge`; `McpAppGadget` in React and Angular; conformance for an untrusted and a trusted app; sequence *MCP App gadget* |
| 07e | this | The MCP path in the capability skill and guides; status of phases 4 and 5 |

**The plan's measure:** "Point Armature at an unmodified third party MCP server with a two line manifest and its
tools and app appear." It holds for the demo's Outage map server, which is written with the MCP SDK alone and knows
nothing of Armature: `OutageMapCapabilityTest` registers its two lines and reads back the expanded capability,
`McpToolsTest` shows its tools as data views and assistant tools, `McpAppGadgetTest` places its app gadget and holds
its tool calls to each trust level, and the conformance scenario shows the view in both hosts. It has not yet been
tried against a server outside this repository; the first one with an MCP App and no credential is the next proof.
