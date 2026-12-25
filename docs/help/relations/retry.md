---
title: "arm:retry"
description: "Try activating a failed capability again."
---

# arm:retry

Try a failed activation again, for example once the service it calls is back. Armature makes the capability `ACTIVE`, or `FAILED` again with the new reason.

| | |
| --- | --- |
| Method | `POST` |
| Address | `/capability/{id}/retry` (the link's `href`) |
| Request | No body. |
| Offered when | The capability is `FAILED`, and you hold `capability:manage`. |
