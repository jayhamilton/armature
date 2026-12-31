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
- **write in a gadget**: say what a Text gadget should say, or ask it to put a description of the board there; the board
  changes at once, and the card has **Undo** (see [Have the assistant write in a gadget](../tasks/write-with-the-assistant.md));
- **explain**: what a gadget shows, what an error means, or how to do something, from the same help pages you are
  reading now, with a **Sources** card that opens the sections it used (see
  [Ask the assistant about Armature](../tasks/ask-about-armature.md));
- **say what is installed**: which capabilities your Armature has, whether each is active, and what one adds: its data
  views, gadgets, skills, and the tools it offers the assistant, with why a tool is left out (see
  [Capabilities](capabilities.md)).

[![The assistant beside a board: it explains why the bill was higher and proposes a new board, with Apply and Reject](../images/proposed-board.png)](../images/proposed-board.png)

## It acts as you

The assistant has your permissions and no more. It changes only boards you may change. A new board, or a change to a
board's layout, is nothing until you apply it. What it writes in one gadget takes effect at once, and you can undo it.
A gadget it added or changed lights up around its edge for a moment, so you can see what is different. Its answers use only the data you may read.

## What services teach it

A service that plugs into Armature as a capability can also bring an optional **assistant skill**: the steps its own team
would take for a kind of request, such as finding out why the site is slow. When your request calls for one, the assistant is given those
steps, and a line under the reply says whose they were. A skill never adds to what the assistant may do. See
[Assistant skills](assistant-skills.md).

## What it needs

The assistant needs a language model. A default installation uses a local model; an administrator can add others
as fallbacks. When no model is reachable, the assistant says so and the rest of Armature keeps working; a question
about Armature itself still gets the guide's best section.

## Related topics

- [Ask the assistant](../tasks/ask-the-assistant.md)
- [Ask the assistant about Armature](../tasks/ask-about-armature.md)
- [Pin an answer to a board](../tasks/pin-an-answer.md)
- [Show Armature in Claude or ChatGPT](../tasks/show-armature-in-claude-or-chatgpt.md)
- [Assistant skills](assistant-skills.md)
- [Capabilities](capabilities.md)
