---
title: Board states
description: Draft, Published, Locked, and Archived, what each allows, and how pausing editing differs from locking.
topic: concept
---

# Board states

Every board on the server has a state, shown in the toolbar's **Board state** label once the server has answered.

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

The toolbar shows **Publish board**, **Lock board**, **Unlock board**, **Archive board**, and **Discard draft** only
when the board offers that change to you now. A missing button means the state or your role does not allow it, not
that something is broken. See [Roles and permissions](roles-and-permissions.md) for who may do which.

On a locked or archived board, and on a board shared with you to read, the gadget library, the layout panel,
dragging, and each gadget's configure and remove buttons are hidden. A change sent anyway is refused with
[This board cannot be changed in its current state](../problems/board-read-only.md).

## Pause editing is not locking

**Pause editing** and **Resume editing** hide the editing controls on your screen only, so you can present a board
without moving a gadget by accident. Nothing changes on the server, and other people can still edit.

## Related topics

- [Publish, lock, or archive a board](../tasks/publish-lock-or-archive-a-board.md)
- [Share a board](../tasks/share-a-board.md)
