---
title: "arm:remove"
description: "Remove a board, gadget, dataset, endpoint, or approved host."
---

# arm:remove

Remove a board, gadget, dataset, or endpoint, or take back the approval of a host.

| | |
| --- | --- |
| Method | `DELETE` |
| Address | The board, gadget instance, dataset, endpoint, or approved host itself (the link's `href`) |
| Request | No body. `If-Match` is honored when sent. |
| Offered when | For a board, you have `board:archive`. For a gadget instance, its board can be changed (as for `arm:configure`). For a dataset or an endpoint, as for `arm:configure`. For an approved host, it was approved on screen, and you may define endpoints. |

A link that is absent means the action is not allowed now, for you, in the board's current state. Do
not build the address yourself: follow the link the board offers.
