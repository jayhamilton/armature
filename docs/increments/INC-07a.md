# INC-07a: MCP servers as capabilities

Spec: [`.work/specs/SPEC-INC-07.md`](../../.work/specs/SPEC-INC-07.md), the INC-07a section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/07a-mcp-servers`, from `08a165e`
(INC-06 complete, PR #46).

## 1. Goal and vision link

The first step of INC-07: Armature becomes an MCP client, and an MCP server becomes a capability from two lines.
Armature reads the rest (who the server is, its tools, and which of them ship an MCP App) from the server itself.
Nothing is called yet beyond `initialize` and `tools/list`: tools reach data views and the assistant in 07b, and
apps become drawn gadgets in 07c and 07d. Serves **consolidation**: a service that already describes itself needs
no manifest written by hand.

## 2. What was built

| Piece | Contents |
| --- | --- |
| `mcpclient` module | `McpConnections`: one MCP Java SDK client per server over streamable HTTP, through the REST endpoints' address allow list (`EndpointClient.allowed`, now public), no redirects, 10 second timeouts, a broken connection dropped and reopened on the next call, all connections closed before the web server's graceful shutdown. Answers in its own records (`McpServerInfo`, `McpTool`, `McpToolResult`, `McpResource`), so no other module sees the SDK |
| Manifest | `trust` (`untrusted`, `limited`, `trusted`; default `untrusted`), `contributes.mcpServers`, `contributes.tools` (server, `prefix`, `include`, `exclude`), a gadget's `app` (server, tool, arguments, origins) instead of `@baseType`, and the short form with `mcpServer`. Schema, validator, and `ManifestSchemaTest` agree, the short form included. The platform's engine version is now `1.1.0` |
| Discovery | `McpDiscovery` expands a short manifest before validation: `serverInfo.name` as publisher, its version (or `0.0.0`), its title as display name, `instructions` as description, the server, all its tools, and one gadget type per tool whose `_meta.ui.resourceUri` names a `ui://` resource (`show_outage_map` becomes `ShowOutageMapApp`). The expansion passes the same checks and conflict rules as any manifest |
| Activation | Each MCP server must answer `initialize`, beside the endpoints' health paths |
| Representation | `trust`, and a count of `mcpServers` in `contributes` |
| Problem | `mcp-server-unavailable` (502), with its help page |
| Demo third party server | `OutageMapServer`, written with the MCP SDK alone (no Armature type, not even the demo scenario: it is told whether the fiber is down), at `/demo/mcp/outage-map`: `list_outages` (read only, structured output), `show_outage_map` (read only, an MCP App with a hand written view at `ui://outage-map/map.html`), `report_outage` (changes things). `capabilities/outage-map/manifest.json` is two lines; the demo registers it at startup and logs and skips it when the server cannot be reached |
| Docs | Manifest reference (the short manifest, `trust`, `mcpServers`, `tools`, `app`), `capabilities/README.md`, `backend/http/mcp-capabilities.http`, the C4 capabilities view, module diagrams, the pattern catalog |

## 3. Diagrams changed

Changed: C4 [capabilities](../architecture/c4/capabilities.svg) (`McpDiscovery`, `McpConnections`, an external MCP
server), module overview and module `capability`. New: module `mcpclient`.

## 4. Decisions

Spec decisions 2, 4, 5, 6 (no Spring AI MCP client starter), and 9 are carried out here. Worth revisiting first:
**decision 2, the short manifest is expanded and the expansion stored.** The Capabilities tab then shows exactly
what Armature read, and an upgrade is the same two lines registered again; the cost is that a server whose tools
change is not followed until then (07b reads the live tool list for the assistant, so only gadget types wait).

Two amendments while building: the representation counts MCP servers but not tools (a count of filters would say
1 for a server with ten tools), and the walkthrough is its own `.http` file run against a real server, since
`HttpFileTest` has no port for Armature to reach its own MCP server on.

## 5. Evidence

- `OutageMapCapabilityTest` (real port): the two line manifest becomes *Outage map* 1.0.0 with its description,
  `untrusted`, one MCP server, its tools, and the `ShowOutageMapApp` gadget type; activating it reaches `ACTIVE`; a
  server that does not answer is refused with `mcp-server-unavailable` and nothing is stored; a short manifest with
  a member it may not have is refused before the server is read; the same server under another id is refused
  because its gadget type is taken; a server outside the allow list is a field problem at `/mcpServer`.
- `ManifestValidatorTest`: every new rule at its pointer (trust, addresses, tool filters, prefixes, an MCP data
  source without its tool, a gadget with both or neither of `@baseType` and `app`, origins), a valid MCP manifest,
  and the short form's own members.
- The whole backend suite passes locally (JDK 21) apart from `ModuleDocumentationTest`'s canvas step, which fails
  only in this workspace (as before INC-07); the module diagrams were written from its PlantUML steps.

## 6. Not done and why

- **Tools are listed, not used:** data views over MCP tools and the assistant's MCP tools are 07b.
- **App gadget types are contributed but not drawn:** a placed `ShowOutageMapApp` has no element until 07c and 07d.
- **No credentials for MCP servers:** a server that needs a token cannot be registered yet (out of scope).

## 7. Next part's entry criteria

07b (MCP tools for data views and the assistant) starts from this merge with every check green.
