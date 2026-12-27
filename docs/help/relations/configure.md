---
title: "arm:configure"
description: Change a board, gadget, or dataset.
---

# arm:configure

Change a board, gadget, or dataset.

| | |
| --- | --- |
| Method | `PATCH` |
| Address | The board, gadget instance, or dataset itself (the link's `href`) |
| Request | JSON Patch (`application/json-patch+json`) or merge patch, with `If-Match` (a dataset needs none). A board's rows change through `/board/{id}/row`, its gadgets through `/gadgetInstance`. |
| Offered when | The board is `DRAFT` or `PUBLISHED` and you have `board:edit` on it. For a dataset, you made it, or you have `board:edit` in its organization. |

A link that is absent means the action is not allowed now, for you, in the board's current state. Do
not build the address yourself: follow the link the board offers.
