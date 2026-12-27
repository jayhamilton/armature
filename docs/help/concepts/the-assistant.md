---
title: The assistant
description: What the assistant can do for you, what it acts as, and what it needs to run.
topic: concept
---

# The assistant

The assistant is a chat panel beside your board. Ask in plain words, and it can:

- **answer with data**: it finds the data that answers your question and shows it as a gadget in an *Answer* card,
  which you can pin to a board (see [Pinned answers](pinned-answers.md));
- **propose a board**: a new board, or changes to the one on screen, shown as a *Proposed board* card that you
  apply, reject, or later undo (see [Apply a proposed board](../tasks/apply-a-proposed-board.md));
- **explain**: what a gadget shows, what an error means, or how to do something, from the same help pages you are
  reading now.

[![The assistant beside a board: it explains why the bill was higher and proposes a new board, with Apply and Reject](../images/proposed-board.png)](../images/proposed-board.png)

## It acts as you

The assistant has your permissions and no more. It proposes changes only to boards you may change, and a proposal is
nothing until you apply it. Its answers use only the data you may read.

## What it needs

The assistant needs a language model. A default installation uses a local model; an administrator can add others
as fallbacks. When no model is reachable, the assistant says so and the rest of Armature keeps working.

## Related topics

- [Ask the assistant](../tasks/ask-the-assistant.md)
- [Pin an answer to a board](../tasks/pin-an-answer.md)
- [Capabilities](capabilities.md)
