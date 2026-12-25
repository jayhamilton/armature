---
title: "arm:enable"
description: "Enable a disabled capability again."
---

# arm:enable

Enable a disabled capability. It returns to `INACTIVE`, offers its contributions again, and activates on its next activation event or use.

| | |
| --- | --- |
| Method | `POST` |
| Address | `/capability/{id}/enable` (the link's `href`) |
| Request | No body. |
| Offered when | The capability is `DISABLED`, and you hold `capability:manage`. |
