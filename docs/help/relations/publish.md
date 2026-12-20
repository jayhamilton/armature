---
title: "arm:publish"
description: Publish a board.
---

# arm:publish

Publish a board.

| | |
| --- | --- |
| Method | `POST` |
| Address | `/board/{id}/publish` (the link's `href`) |
| Request | No body, `If-Match` required. Answers `200` with the board, now `PUBLISHED`. |
| Offered when | The board is `DRAFT` and you have `board:publish`. |

A link that is absent means the action is not allowed now, for you, in the board's current state. Do
not build the address yourself: follow the link the board offers.
