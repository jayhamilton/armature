---
title: "arm:app"
description: "Read the MCP App that draws this gadget: its view, its trust level, and what the view may do."
---

# arm:app

Read the MCP App that draws a gadget: a capability's own view of one of its tools (SPEC-INC-07). A gadget's data
(`GET /gadgetInstance/{id}/data`) carries `arm:app` when the gadget is drawn by an app; the data itself is the
tool's result, which a host hands the view.

| | |
| --- | --- |
| Method | `GET` |
| Address | `/gadgetInstance/{id}/app` (the link's `href`) |
| Answer | `McpApp`: the view's `html` with a content security policy first, the capability's `trust`, the `origins` the view may reach, the `allowedMethods` a host should pass on from the view, and `arm:app-tool` when the view may call tools. |
| Offered when | The gadget's data source is a capability's MCP App tool, and you may read the board. |

A host shows the HTML in an iframe with `sandbox="allow-scripts"` and no `allow-same-origin`, and refuses any
message from the view whose method is not in `allowedMethods` ([ADR-0030](../../adr/0030-mcp-app-trust-model.md)).
