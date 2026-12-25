---
title: "arm:activate"
description: "Activate a capability now: check its dependencies and endpoints, then make it ACTIVE."
---

# arm:activate

Activate a capability now rather than waiting for one of its activation events. Armature checks the capability's dependencies and its endpoints, then makes it `ACTIVE`, or `FAILED` with why.

| | |
| --- | --- |
| Method | `POST` |
| Address | `/capability/{id}/activate` (the link's `href`) |
| Request | No body. |
| Offered when | The capability is `INACTIVE`, and you hold `capability:manage`. |
