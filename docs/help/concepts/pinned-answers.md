---
title: Pinned answers
description: How an answer you pin stays current, and what its states mean.
topic: concept
---

# Pinned answers

When the assistant answers with data, you can pin the answer to a board. It becomes a gadget there, and Armature
keeps it current: it reads the data again when the service says the data changed, and when the answer is more than an
hour old. You do not have to ask the question again.

[![An answer about servers pinned to the board: the card in the assistant says Up to date and Pinned to Online store, and the board shows the same table](../images/pinned-answer.png)](../images/pinned-answer.png)

The answer card shows where the answer is pinned and how current it is:

| Card says | State | Means |
| --- | --- | --- |
| Up to date | FRESH | The value is the latest read |
| Out of date | STALE | The data changed and a new read is due |
| Refreshing | REFRESHING | Armature is reading it now |
| Refresh failed | FAILED | The last read did not work; the last good value stays on the board |

An answer is pinned once. Pinning it again answers [This answer is already pinned](../problems/answer-already-pinned.md).

If you lose access to the board, the pinned answer goes with it. When a pinned answer's data changes because the
service told Armature so, you also get a notice (see [Notifications and channels](notifications-and-channels.md)).

## Related topics

- [Pin an answer to a board](../tasks/pin-an-answer.md)
- [The assistant](the-assistant.md)
