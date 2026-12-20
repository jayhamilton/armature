---
title: "arm:unlock"
description: Unlock a board.
---

# arm:unlock

Unlock a board.

| | |
| --- | --- |
| Method | `POST` |
| Address | `/board/{id}/unlock` (the link's `href`) |
| Request | No body, `If-Match` required. The board becomes `PUBLISHED` and can be changed again. |
| Offered when | The board is `LOCKED` and you have `board:lock`. |

A link that is absent means the action is not allowed now, for you, in the board's current state. Do
not build the address yourself: follow the link the board offers.
