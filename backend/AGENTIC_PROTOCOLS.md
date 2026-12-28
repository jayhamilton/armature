# Agentic protocols

Which agent protocols the backend speaks, and where each is described. This file began as a working log in INC-00a.
Everything on that log's "next steps" list has since been built or decided, so it now says only what is there.

| Protocol | Armature's role | Where | Built in |
| --- | --- | --- | --- |
| MCP | Server: the assistant's five tools, and two tools that answer with an MCP App | `/sse` and `/mcp/message`, with a bearer token from Armature's issuer | INC-03b, INC-03c, INC-07, INC-15a |
| MCP | Client: another server's tools, data, and App become a capability's tools, data sources, and gadgets | `mcpclient` module | INC-07 |
| A2A | Agent: three skills, `compose-board`, `answer-with-gadget`, and `summarize-board` | `/a2a`, card at `/.well-known/agent-card.json` | INC-08 |
| A2A | Client: a peer's skill read as a capability's data view (`A2aSkillSource`) | `a2aclient` module | INC-08 |
| AG-UI | The in app assistant's stream: `RUN_STARTED`, `TEXT_MESSAGE_*`, `TOOL_CALL_*`, `CUSTOM` ui parts, `RUN_FINISHED`, `RUN_ERROR` | `POST /api/agent/chat`, as Server Sent Events; event types in `agent/agui` | INC-03 |

## Notes

- **The tools are the same everywhere.** `AgentTools` holds `navigate_boards`, `compose_board`, `update_gadget`,
  `answer_with_gadget`, and `search_help` as Spring AI `@Tool` methods. `AgentToolConfig` hands them to the MCP server,
  and the in app assistant uses them directly. Each acts as the signed in person, through `AccessPolicy`
  ([ADR-0029](../docs/adr/0029-hateoas-mcp-tools.md), amended for `update_gadget` by
  [ADR-0038](../docs/adr/0038-the-assistant-writes-one-gadget-at-once.md)).
- **MCP Apps:** `present_board_summary` and `present_chart` answer with an interactive view
  ([ADR-0030](../docs/adr/0030-mcp-app-trust-model.md)).
- **A2A peers act for a person** by OAuth token exchange ([ADR-0031](../docs/adr/0031-a2a-peers-act-for-a-person.md)).
- **AG-UI is written by hand.** No AG-UI library is a dependency; the events are small records in `agent/agui`.

## Where to read more

- [`README.md`](README.md): endpoints, the tool table, and how to connect an MCP client.
- [`MODEL_INTEGRATION.md`](MODEL_INTEGRATION.md): the model layer and the plan these protocols came from.
- [`docs/developer/extend/copilot-and-codex.md`](../docs/developer/extend/copilot-and-codex.md): using Armature from
  GitHub Copilot and Codex.
- Increment reports: [INC-03e](../docs/increments/INC-03e.md), [INC-07e](../docs/increments/INC-07e.md),
  [INC-08e](../docs/increments/INC-08e.md), [INC-15a](../docs/increments/INC-15a.md).
