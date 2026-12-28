---
title: Share a board
description: Give a colleague in your organization a Viewer, Editor, or Owner role on a board, and take it back.
topic: task
---

# Share a board

A board's Owner, or an Org Admin, can share it with someone in the same organization as a **Viewer**, **Editor**, or
**Owner** (see [Roles and permissions](../concepts/roles-and-permissions.md)).

## Steps

1. Open the board.
2. Open **More board actions** (the three dots beside the board's title) and choose **Share board**. The command is
   there only if you may share this board.
3. The dialog lists who holds a role on the board now, with their email and role.
4. To share, choose a **Person** from your organization, choose a **Role**, and select **Share**. People who already
   hold a role, and the board's owner, are not offered.
5. To take a role back, select **Remove** beside the person. It takes effect at once.
6. To change someone's role, remove them, then share again with the new role.
7. Select **Done** to close the dialog.

If the server refuses a change, the dialog says why and nothing is changed. A board kept only in this browser, with
no server, cannot be shared.

## Through the API

Scripts and agents can do the same with Armature's API, for example with the requests in `backend/http/sharing.http`.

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
