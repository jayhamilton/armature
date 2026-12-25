---
title: "arm:unregister"
description: "Remove a capability from this Armature."
---

# arm:unregister

Remove a capability. Its manifest and settings are forgotten. Disable it first if it is active; registering it again later starts it fresh.

| | |
| --- | --- |
| Method | `DELETE` |
| Address | `/capability/{id}` (the link's `href`) |
| Request | No body. |
| Offered when | The capability is not `ACTIVATING` or `ACTIVE`, and you hold `capability:manage`. |
