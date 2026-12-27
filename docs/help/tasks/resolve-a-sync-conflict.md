---
title: Resolve a sync conflict
description: Choose what to keep when a board changed somewhere else, or a change of yours was refused.
topic: task
---

# Resolve a sync conflict

The bar at the top of the screen shows **Sync conflict** when a board you changed was saved by someone else first, and **Sync error** when
the server refused a change of yours.

## Steps

1. Select **Sync conflict** or **Sync error** at the top of the screen. A dialog shows the board, what happened, and the
   problem's code.

   [![The dialog for a board that changed somewhere else, with the choices for what to keep](../images/sync-conflict.png)](../images/sync-conflict.png)

2. Choose one:
   - **Reapply my changes** (a conflict): your change is sent again on top of the newer version.
   - **Discard my changes** (a refused change): your change is dropped.
   - **Load the current version**: the board reloads as it is on the server.
   - **Read about this**: the help page for the problem opens.
   - **Ask the assistant**: the assistant explains the problem.
3. Select **Close** when you are done.

## Result

The status returns to **Synced** once your browser and the server agree.

## Related topics

- [Working offline and sync](../concepts/working-offline-and-sync.md)
- [The board changed since you last read it](../problems/board-version-conflict.md)
