---
title: "arm:refresh"
description: "Refresh a pinned answer now: read its gadget's data source again."
---

# arm:refresh

Refresh a pinned answer now. Armature reads the pinned gadget's data source as you, and answers with
the pinned answer as the refresh left it: `FRESH` with the new value, or `FAILED` with why.

| | |
| --- | --- |
| Method | `POST` |
| Address | `/pinnedAnswer/{id}/refresh` (the link's `href`) |
| Request | No body. |
| Offered when | The pinned answer is `FRESH`, `STALE`, or `FAILED`; not while a refresh is running (`REFRESHING`). |

You rarely need it: Armature refreshes a pinned answer by itself when its data source says the data
changed, and when the value is older than an hour.
