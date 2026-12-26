---
title: Publish, lock, or archive a board
description: Move a board through its states with the toolbar's lifecycle buttons.
topic: task
---

# Publish, lock, or archive a board

## Steps

1. Open the board. The toolbar shows its **Board state**.
2. Select the change you want. Only the changes the board offers you now are shown:

| Button | From | To | Needs |
| --- | --- | --- | --- |
| **Publish board** | Draft | Published | Owner or Org Admin |
| **Discard draft** | Draft | Archived | Owner or Org Admin |
| **Lock board** | Published | Locked | Owner or Org Admin |
| **Unlock board** | Locked | Published | Owner or Org Admin |
| **Archive board** | Published | Archived | Owner or Org Admin |

The state label changes, and everyone who has the board open sees the new state.

## If it is refused

- [This change is not allowed in the current state](../problems/transition-not-allowed.md): someone changed the
  board's state first. The problem offers the changes that are possible now.
- [The board changed since you last read it](../problems/board-version-conflict.md): load the current version and try again.

## Related topics

- [Board states](../concepts/board-states.md)
- [Roles and permissions](../concepts/roles-and-permissions.md)
