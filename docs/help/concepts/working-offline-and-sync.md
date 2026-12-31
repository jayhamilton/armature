---
title: Working offline and sync
description: Why your boards live in your browser first, what each sync status means, and what happens on a conflict.
topic: concept
---

# Working offline and sync

Armature keeps a copy of your boards in your browser and sends your changes to the server one at a time. You can keep
working on a train or through a dropped connection: the changes wait and go once you are back. Armature reads the
server again when it starts, when you come back to its window, and when the network returns.

## The sync status

The bar at the top of the screen shows where your changes are. Hover over it to read the same in a sentence. While everything is synced it shows only its cloud, and every other status shows its words too.

| Status | Means | You can |
| --- | --- | --- |
| On this device | No server is connected; boards are kept in this browser only | Nothing to do |
| Sign in to sync | Your changes are kept here and sync once you sign in | Select it to sign in |
| Syncing | Your changes are being sent | Wait |
| Synced | Every change is saved on the server | Nothing to do |
| Offline | Your changes are kept and sync when you are back online | Keep working |
| Sync conflict | A board changed somewhere else; choose what to keep | Select it, see [Resolve a sync conflict](../tasks/resolve-a-sync-conflict.md) |
| Sync error | The server refused a change | Select it to see what happened and why |

## Conflicts

Every board has a version. When you change a board, your browser says which version it changed. If someone else saved
a newer version first, the server refuses yours with [The board changed since you last read it](../problems/board-version-conflict.md),
and you choose: send your change again on top of theirs, or drop yours and load the current board.

[![The problem dialog for a sync conflict, over the board](../images/sync-conflict.png)](../images/sync-conflict.png)

## Good to know

- Changes to board content made on another device appear the next time your browser reads the server, not at once.
  Gadget data and state changes (a board being locked, for example) do arrive at once.
- **Log out** ends your session but leaves your boards and any unsent changes in this browser. Use one browser
  profile per person: if someone else signs in on the same profile, the waiting changes would be sent as theirs.

## Related topics

- [Sign in and out](../tasks/sign-in-and-out.md)
- [Resolve a sync conflict](../tasks/resolve-a-sync-conflict.md)
- [Problems and help](problems-and-help.md)
