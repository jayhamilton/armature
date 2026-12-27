---
title: Board states
description: Draft, Published, Locked, and Archived, what each allows, and how pausing editing differs from locking.
topic: concept
---

# Board states

Every board on the server has a state, shown beside the board's title once the server has answered.

| State | What it means | Can the board be changed? |
| --- | --- | --- |
| Draft | New boards start here. Work in progress. | Yes |
| Published | Ready for the people it is shared with. | Yes |
| Locked | Frozen for now, for example during a review. | No, until it is unlocked |
| Archived | Kept for the record. | No |

```text
Draft ──publish──▶ Published ──lock──▶ Locked
  │                    │  ◀──unlock──
  └──discard──▶ Archived ◀──archive──┘
```

The bar beside the board's title offers **Publish** and **Unlock** as a button, and **Lock board**, **Archive board**,
and **Discard draft** under **More board actions** (⋮), only when the board offers that change to you now. A missing one means the state or your role does not allow it, not
that something is broken. See [Roles and permissions](roles-and-permissions.md) for who may do which.

[![A published board: its state beside Add gadget and Layout, and Pause editing, Lock board, and Archive board under More board actions](../images/board-actions.png)](../images/board-actions.png)

On a locked or archived board, and on a board shared with you to read, **Add gadget**, **Layout**,
dragging, and each gadget's configure and remove buttons are hidden. A change sent anyway is refused with
[This board cannot be changed in its current state](../problems/board-read-only.md).

## Pause editing is not locking

**Pause editing**, under **More board actions** (⋮), hides the editing controls on your screen only, so you can present
a board without moving a gadget by accident. **Resume editing** then shows beside the title. Nothing changes on the server, and other people can still edit.

## Related topics

- [Publish, lock, or archive a board](../tasks/publish-lock-or-archive-a-board.md)
- [Share a board](../tasks/share-a-board.md)
