---
title: Share a board
description: Give a colleague in your organization a Viewer, Editor, or Owner role on a board, and take it back.
topic: task
---

# Share a board

A board's Owner, or an Org Admin, can share it with someone in the same organization as a **Viewer**, **Editor**, or
**Owner** (see [Roles and permissions](../concepts/roles-and-permissions.md)).

There is no sharing screen yet. Sharing is done through Armature's API, for example with the requests in
`backend/http/sharing.http`, or by asking someone who runs your installation.

## Steps (through the API)

1. Find the person: `GET /user?email=bob@example.com`. Note their `id`.
2. Share the board:

   ```http
   POST /roleAssignment
   Content-Type: application/json

   { "user":  { "id": "<their id>" },
     "role":  { "id": "board-viewer" },
     "scope": { "@referredType": "Board", "id": "<the board's id>" } }
   ```

   The role is `board-viewer`, `board-editor`, or `board-owner`. Armature answers `201` with the new assignment.
3. To see who has a role on the board: `GET /roleAssignment?scope.id=<the board's id>`.
4. To take a role back: `DELETE /roleAssignment/<assignment id>`.

## Rules

- The person must be an active member of the board's organization, and not its owner.
- One role per person per board. Sharing again answers [The board is already shared with this person](../problems/already-shared.md); remove the
  existing role first to change it.
- Deleting a board removes its shares.

## Related topics

- [Roles and permissions](../concepts/roles-and-permissions.md)
- [arm:share](../relations/share.md)
