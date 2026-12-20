---
title: "arm:remove"
description: Remove a board or gadget.
---

# arm:remove

Remove a board or gadget.

| | |
| --- | --- |
| Method | `DELETE` |
| Address | The board (or gadget instance) itself (the link's `href`) |
| Request | No body. `If-Match` is honored when sent. |
| Offered when | For a board, you have `board:archive`. For a gadget instance, its board can be changed (as for `arm:configure`). |

A link that is absent means the action is not allowed now, for you, in the board's current state. Do
not build the address yourself: follow the link the board offers.
