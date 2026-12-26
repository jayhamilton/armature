---
title: "arm:send"
description: "Send a digest now, as its schedule would."
---

# arm:send

Send a digest now. Armature builds it as you, from what each gadget on the board shows now, and sends it on the
digest's channels (or your preference's chain when it names none), as its schedule would. The digest's next run moves
on from now.

| | |
| --- | --- |
| Method | `POST` |
| Address | `/digest/{id}/send` (the link's `href`) |
| Request | No body. |
| Offered when | Always, on your own digests. |

The answer is the digest with `lastRun`: when it went, on which channels, and a link to the notification that shows
exactly what each channel was sent.
