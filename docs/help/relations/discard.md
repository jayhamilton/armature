---
title: "arm:discard"
description: Discard a draft.
---

# arm:discard

Discard a draft.

| | |
| --- | --- |
| Method | `POST` |
| Address | `/board/{id}/discard` (the link's `href`) |
| Request | No body, `If-Match` required. The board becomes `ARCHIVED`. |
| Offered when | The board is `DRAFT` and you have `board:archive`. |

A link that is absent means the action is not allowed now, for you, in the board's current state. Do
not build the address yourself: follow the link the board offers.
