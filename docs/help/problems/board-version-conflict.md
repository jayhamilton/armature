---
type: https://jayhamilton.github.io/armature/problems/board-version-conflict
title: The board changed since you last read it
status: 412
code: ARM-BOARD-412-VERSION-CONFLICT
---

# The board changed since you last read it

## What happened

A change to a board, one of its rows, or one of its gadget instances was refused because the board is no longer at the version the change was made from. Nothing was changed.

## Why

Every board has a `version` that goes up by one with each change, and every board, row, and gadget instance response carries it as the `ETag` header. A change names the version it was made from in `If-Match`. Someone else (another browser, device, person, or agent) saved a change to the same board after you read it, so applying yours could have overwritten theirs. Rows and gadget instances share their board's version, so a change anywhere on the board counts. The `detail` says which version the board is at now.

## What you can do

- Follow `_links.current` to read the board as it is now.
- Look at what changed, apply your change again to that copy, and send it with the new `ETag` in `If-Match`.
- To overwrite whatever is there on purpose, send `If-Match: *`. Use this only when losing the other change is acceptable.

## For the assistant

Do not retry the same request. Read the board from `_links.current`, tell the person what changed since they last saw it, and ask whether their change still applies before sending it again with the new `ETag`.
