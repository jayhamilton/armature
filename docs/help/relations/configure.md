---
title: "arm:configure"
description: Change a board or gadget.
---

# arm:configure

Change a board or gadget.

| | |
| --- | --- |
| Method | `PATCH` |
| Address | The board (or gadget instance) itself (the link's `href`) |
| Request | JSON Patch (`application/json-patch+json`) or merge patch, with `If-Match`. A board's rows change through `/board/{id}/row`, its gadgets through `/gadgetInstance`. |
| Offered when | The board is `DRAFT` or `PUBLISHED` and you have `board:edit` on it. |

A link that is absent means the action is not allowed now, for you, in the board's current state. Do
not build the address yourself: follow the link the board offers.
