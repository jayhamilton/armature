---
title: "arm:undo"
description: "Undo an applied board composition: the board goes back to how it was before."
---

# arm:undo

Undo an applied board composition: the board goes back to how it was before.

| | |
| --- | --- |
| Method | `POST` |
| Address | `/boardComposition/{id}/undo` (the link's `href`) |
| Request | No body. The board must still be at the composition's `appliedVersion` (otherwise `composition-out-of-date`). Undo is a new change, not a rewind; undoing a new board removes it. The composition becomes `UNDONE`. |
| Offered when | The composition is `APPLIED` and you have `board:edit` on its board (`board:archive` when it made the board). |

A link that is absent means the action is not allowed now, for you, in the composition's current
state. Do not build the address yourself: follow the link the composition offers.
