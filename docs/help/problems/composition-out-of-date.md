---
type: https://jayhamilton.github.io/armature/problems/composition-out-of-date
title: The board changed after this composition was proposed
status: 409
code: ARM-COMPOSITION-409-OUT-OF-DATE
---

# The board changed after this composition was proposed

## What happened

Applying or undoing a board composition was refused because the board is no longer the version the composition was made for. Nothing was changed, on the board or on the composition. The `detail` names both versions.

## Why

A composition is a whole board proposed against one version of it, and applying it replaces the board's rows and gadgets in one step. If someone changed the board in between, applying it would quietly throw their change away, so Armature refuses instead. Undo works the same way: it puts the board back only while nobody has changed it since the apply.

## What you can do

- Read the board again (the `current` link) to see what changed.
- Propose again from the board as it is now, and apply that composition instead.
- If the problem offers `arm:reject`, reject the old composition so it is not applied by mistake later.

## For the assistant

Say that the board changed since the proposal and that nothing was applied. Read the board through its `current` link, compose again from what is there now, and show the new diff before applying. Never retry the same composition.
