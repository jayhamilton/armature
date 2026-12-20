---
title: "arm:lock"
description: Lock a board.
---

# arm:lock

Lock a board.

| | |
| --- | --- |
| Method | `POST` |
| Address | `/board/{id}/lock` (the link's `href`) |
| Request | No body, `If-Match` required. The board becomes `LOCKED`: read only until unlocked. |
| Offered when | The board is `PUBLISHED` and you have `board:lock`. |

A link that is absent means the action is not allowed now, for you, in the board's current state. Do
not build the address yourself: follow the link the board offers.
