---
title: "arm:apply"
description: "Apply a board composition: the board takes the proposed shape in one change."
---

# arm:apply

Apply a board composition: the board takes the proposed shape in one change.

| | |
| --- | --- |
| Method | `POST` |
| Address | `/boardComposition/{id}/apply` (the link's `href`) |
| Request | No body. The board must still be at the composition's `baseVersion` (otherwise `composition-out-of-date`). The composition becomes `APPLIED`. |
| Offered when | The composition is `PROPOSED` and you have `board:edit` on its board (or it makes a new board). |

A link that is absent means the action is not allowed now, for you, in the composition's current
state. Do not build the address yourself: follow the link the composition offers.
