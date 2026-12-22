---
title: "arm:board"
description: "The board a composition changes, or a pinned answer is on."
---

# arm:board

The board a board composition changes, or made, or the board a pinned answer is pinned to.

| | |
| --- | --- |
| Method | `GET` |
| Address | `/board/{id}` (the link's `href`) |
| Offered when | The board exists and you may read it: always for a composition of an existing board, once applied for one that makes a new board, and on a pinned answer while its board is there. |

Read it to see the board as it is now, for example after `composition-out-of-date`.
