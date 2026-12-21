---
title: "arm:board"
description: "The board a composition changes."
---

# arm:board

The board a board composition changes, or made.

| | |
| --- | --- |
| Method | `GET` |
| Address | `/board/{id}` (the link's `href`) |
| Offered when | The board exists and you may read it: always for a composition of an existing board, and once applied for one that makes a new board. |

Read it to see the board as it is now, for example after `composition-out-of-date`.
