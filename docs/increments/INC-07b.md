# INC-07b: MCP tools for data views and the assistant

Spec: [`.work/specs/SPEC-INC-07.md`](../../.work/specs/SPEC-INC-07.md), the INC-07b section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/07b-mcp-tools`, from 07a (PR #47).

## 1. Goal and vision link

07a made an MCP server a capability; this part puts its tools to work. A data view can read a tool's structured
result like any REST endpoint, and the assistant gets each capability's tools for the turn, prefixed and filtered
by the manifest, so a question about outages can be answered by the Outage map server with no Armature code for
it. Serves **consolidation**: the assistant's reach grows with each registered server.

## 2. What was built

| Piece | Contents |
| --- | --- |
| `McpToolSource` | A data source strategy (`{ "@type": "McpToolSource", "server", "tool", "arguments" }`) in the capability module: the server id is looked up in the manifest of the capability that contributed the source, the tool is called, and its `structuredContent` (or first text read as JSON) is the data; `isError` and an unreachable server are `data-source-unavailable`. Shaping and `poll` or `none` updates work as for any source |
| Assistant tools | Agent port `ContributedToolProvider`, implemented by `CapabilityTools`: for each live capability's `contributes.tools` filter, the server's tools listed now, named `<prefix>_<tool>`, those `include` lets through and `exclude` does not, and of those only read only tools unless the capability is `trusted`. Offered only to someone signed in; calling one activates the capability first; one server being down leaves the others' tools in the turn. The system prompt lists them under *Tools from connected services* |
| `GET /capability/{id}/tool` | Every tool the capability's servers list: `id` (the assistant's name for it), the server's `name`, `readOnly`, `app` (its `ui://` resource, if any), `offered`, and `why` not. TMF 630 query rules; `GET /capability/{id}/tool/{tool}` reads one |
| Conflicts | Two capabilities may not give tools the same prefix |
| Docs | Manifest reference (`McpToolSource` members), contribution points (`mcpServers`, `tools`), the strategy registry page, the walkthrough, the pattern catalog |

## 3. Diagrams changed

None: no module dependency changed (the capability module already used the agent and datasource modules).

## 4. Decisions

Spec decision 6 is carried out. One amendment: `McpToolSource` reads capabilities from the repository, not the
registry, because the registry's activation check reads sources through the data source registry, and a source
that needed the registry would make the two depend on each other.

Worth revisiting first: **an unannotated tool counts as one that changes things**, as the MCP specification's
defaults say, so a server that does not annotate its tools offers the assistant nothing until it is `trusted`.
That is the safe reading; the tool list's `why` says so for each tool.

## 5. Evidence

`McpToolsTest` (real port): a data view over `list_outages` reads the demo's outages, and the fiber cut appears
when the scenario moves to `OUTAGE`; the two line Outage map offers `outage_map_list_outages` and
`outage_map_show_outage_map` but not `outage_map_report_outage`, and nothing to nobody; a `trusted` manifest with
its own prefix and an `exclude` offers `desk_report_outage` but not `desk_show_outage_map`, and calling the tools
reports an outage and lists it; the tool list says which tools are offered and why the write is not. The whole
backend suite passes locally apart from the known canvas step.

**Not measured:** whether a model chooses the contributed tools well. That needs a model, which the owner asked
on 2026-12-21 not to need for now.

## 6. Not done and why

- **App gadgets are still not drawn:** 07c (server) and 07d (hosts).
- **No `resources/updated` push:** MCP sources poll or do not update.

## 7. Next part's entry criteria

07c (MCP App gadgets on the server) starts from this merge with every check green.
