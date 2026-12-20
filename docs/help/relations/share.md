---
title: "arm:share"
description: Share a board.
---

# arm:share

Share a board.

| | |
| --- | --- |
| Method | `POST` |
| Address | `/roleAssignment` (the link's `href`); the board's shares are `GET /roleAssignment?scope.id={board id}` |
| Request | `{ "user": { "id": ... }, "role": { "id": "board-viewer" }, "scope": { "@referredType": "Board", "id": ... } }`, with `board-editor` or `board-owner` for the other roles; find the person with `GET /user`. |
| Offered when | You have `board:share` on the board. |

A link that is absent means the action is not allowed now, for you, in the board's current state. Do
not build the address yourself: follow the link the board offers.
