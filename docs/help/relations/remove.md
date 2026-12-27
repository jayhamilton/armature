---
title: "arm:remove"
description: Remove a board, gadget, or dataset.
---

# arm:remove

Remove a board, gadget, or dataset.

| | |
| --- | --- |
| Method | `DELETE` |
| Address | The board, gadget instance, or dataset itself (the link's `href`) |
| Request | No body. `If-Match` is honored when sent. |
| Offered when | For a board, you have `board:archive`. For a gadget instance, its board can be changed (as for `arm:configure`). For a dataset, as for `arm:configure`. |

A link that is absent means the action is not allowed now, for you, in the board's current state. Do
not build the address yourself: follow the link the board offers.
