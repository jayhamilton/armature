---
title: Publish, lock, or archive a board
description: Move a board through its states from the bar beside its title.
topic: task
---

# Publish, lock, or archive a board

## Steps

1. Open the board. Beside its title is its state, such as **Draft**.
2. Select the change you want. The likely next step, **Publish** or **Unlock**, has its own button; the others are in
   **More board actions** (⋮). Only the changes the board offers you now are shown:

   [![A published board with More board actions open: Pause editing, Lock board, and Archive board](../images/board-actions.png)](../images/board-actions.png)

| Change | From | To | Needs |
| --- | --- | --- | --- |
| **Publish board** | Draft | Published | Owner or Org Admin |
| **Discard draft** | Draft | Archived | Owner or Org Admin |
| **Lock board** | Published | Locked | Owner or Org Admin |
| **Unlock board** | Locked | Published | Owner or Org Admin |
| **Archive board** | Published | Archived | Owner or Org Admin |

**Discard draft** and **Archive board** ask you to confirm first, because an archived board cannot be brought back.

The state label changes, and everyone who has the board open sees the new state.

## If it is refused

- [This change is not allowed in the current state](../problems/transition-not-allowed.md): someone changed the
  board's state first. The problem offers the changes that are possible now.
- [The board changed since you last read it](../problems/board-version-conflict.md): load the current version and try again.

## Related topics

- [Board states](../concepts/board-states.md)
- [Roles and permissions](../concepts/roles-and-permissions.md)
