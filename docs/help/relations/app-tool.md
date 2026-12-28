---
title: "arm:app-tool"
description: "Call a tool for a gadget's MCP App, as far as its capability's trust level allows."
---

# arm:app-tool

Call one of the app's server's tools for a gadget's MCP App, when the view asks with `tools/call` (SPEC-INC-07).

| | |
| --- | --- |
| Method | `POST` |
| Address | `/gadgetInstance/{id}/app/tool` (the link's `href`) |
| Request | `{ "name": "list_incidents", "arguments": {} }`, the name as the app's server knows it. |
| Answer | The MCP `CallToolResult` (`content`, `structuredContent`, `isError`), for the host to hand the view unchanged. |
| Offered when | The capability is `limited` or `trusted`. A `limited` app may call its own server's read only tools that the manifest's tools filter includes; a `trusted` one may also call tools that change things, for people who may change the board. Anything else is `app-tool-not-allowed`. |
