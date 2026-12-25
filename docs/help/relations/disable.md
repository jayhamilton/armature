---
title: "arm:disable"
description: "Disable a capability: its contributions go until it is enabled again."
---

# arm:disable

Disable a capability. Its gadget types, data sources, menu items, settings, and help stop being offered. Gadgets already on boards stay where they are and say why they have no data; enabling the capability brings them back.

| | |
| --- | --- |
| Method | `POST` |
| Address | `/capability/{id}/disable` (the link's `href`) |
| Request | No body. |
| Offered when | The capability is `INACTIVE`, `ACTIVE`, or `FAILED`, and you hold `capability:manage`. |
