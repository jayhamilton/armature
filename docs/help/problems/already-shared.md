---
type: https://jayhamilton.github.io/armature/problems/already-shared
title: The board is already shared with this person
status: 409
code: ARM-SHARE-409-ALREADY-SHARED
---

# The board is already shared with this person

## What happened

You tried to share a board with someone who already has a role on it. Nothing was changed. The detail names the person and the role they hold, and the problem links to that assignment as `current`.

## Why

A person holds at most one role on a board (Viewer, Editor, or Owner), so that the list of who a board is shared with always shows one line per person. Sharing again, even at a different role, would give the same person two lines.

## What you can do

- If the person already has the role you wanted, there is nothing to do.
- To change their role, remove the current assignment (send `DELETE` to the `current` link), then share the board again with the new role.

## For the assistant

Do not retry the same request: the answer will be the same. Tell the person which role the other person already holds. If they want a different role, offer to remove the current assignment and share again, and ask before doing it, because removing it takes the board away from that person until it is shared again.
