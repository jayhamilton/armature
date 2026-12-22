---
title: "arm:pin"
description: "Pin an answer to a board, as a gadget Armature keeps current."
---

# arm:pin

Pin an answer to a board: the answer's gadget is added in a new one column row at the bottom of the
board, and a pinned answer keeps it current.

| | |
| --- | --- |
| Method | `POST` |
| Address | `/answer/{id}/pin` (the link's `href`) |
| Request | Optional body `{ "board": { "id": "..." } }`. Without a board, the board you last pinned to, or a new *Pinned answers* board. Needs `answer:pin` on the board, and a board that is not locked or archived. Answers `201` with the pinned answer. |
| Offered when | The answer is yours and is not pinned yet. Once it is, the answer offers `arm:pinnedAnswer` instead. |

A link that is absent means the action is not allowed now. Do not build the address yourself: follow
the link the answer offers.
