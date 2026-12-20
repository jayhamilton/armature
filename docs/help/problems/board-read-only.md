---
type: https://jayhamilton.github.io/armature/problems/board-read-only
title: This board cannot be changed in its current state
status: 409
code: ARM-BOARD-409-READ-ONLY
---

# This board cannot be changed in its current state

## What happened

A change to the board's details, rows, or gadgets was refused because the board is locked or archived. Nothing was changed. The `detail` names the board's state.

## Why

A `LOCKED` board is read only until someone who may lock boards unlocks it; an `ARCHIVED` board is kept for reference and no longer changes. Only `DRAFT` and `PUBLISHED` boards can be edited. A board's `arm:configure` link is present only when you may change it.

## What you can do

- If the problem offers `arm:unlock`, you may unlock the board, make the change, and lock it again.
- Otherwise ask the board's owner or an organization admin to unlock it.
- Read the board again (the `current` link) to see its state and the links it offers you now.

## For the assistant

Say that the board is locked or archived and that nothing changed. If the problem carries `arm:unlock`, offer to unlock the board first; never retry the change without it.
