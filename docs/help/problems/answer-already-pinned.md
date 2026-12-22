---
type: https://jayhamilton.github.io/armature/problems/answer-already-pinned
title: This answer is already pinned
status: 409
code: ARM-ANSWER-409-PINNED
---

# This answer is already pinned

## What happened

Pinning an answer was refused because the same answer is already pinned to a board. Nothing was added to any board. The `detail` names the board it is on.

## Why

An answer is pinned once, as one gadget that Armature keeps current. Pinning it again would make two gadgets that refresh the same answer and could drift apart, so Armature refuses and points to the pinned answer it already has.

## What you can do

- Open the pinned answer (the `pinnedAnswer` link) to see the board and gadget it became.
- To have the same question on another board, ask the assistant again and pin the new answer there.
- To move it, remove the pinned gadget from its board first; the answer can then be pinned again.

## For the assistant

Say that this answer is already pinned and where, from the `pinnedAnswer` link. Do not retry the pin. If the person wants it on another board, answer the question again and offer that new answer's pin.
