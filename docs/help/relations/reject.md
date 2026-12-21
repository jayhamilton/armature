---
title: "arm:reject"
description: "Reject a board composition, leaving the board as it is."
---

# arm:reject

Reject a board composition, leaving the board as it is.

| | |
| --- | --- |
| Method | `POST` |
| Address | `/boardComposition/{id}/reject` (the link's `href`) |
| Request | No body. The composition becomes `REJECTED`, which is final. |
| Offered when | The composition is `PROPOSED` and you have `board:edit` on its board (or it makes a new board). |

A link that is absent means the action is not allowed now, for you, in the composition's current
state. Do not build the address yourself: follow the link the composition offers.
