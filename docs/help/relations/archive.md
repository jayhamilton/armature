---
title: "arm:archive"
description: Archive a board.
---

# arm:archive

Archive a board.

| | |
| --- | --- |
| Method | `POST` |
| Address | `/board/{id}/archive` (the link's `href`) |
| Request | No body, `If-Match` required. The board becomes `ARCHIVED`: kept for reference, never changed again. |
| Offered when | The board is `PUBLISHED` and you have `board:archive`. |

A link that is absent means the action is not allowed now, for you, in the board's current state. Do
not build the address yourself: follow the link the board offers.
