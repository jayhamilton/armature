---
title: "arm:configure"
description: "Change a board, gadget, dataset, or endpoint."
---

# arm:configure

Change a board, gadget, dataset, or endpoint.

| | |
| --- | --- |
| Method | `PATCH`; `PUT` for an endpoint |
| Address | The board, gadget instance, dataset, or endpoint itself (the link's `href`) |
| Request | JSON Patch (`application/json-patch+json`) or merge patch, with `If-Match` (a dataset needs none). An endpoint is sent whole, as JSON; a blank `credentialValue` keeps the saved one while the address stays on the same service. A board's rows change through `/board/{id}/row`, its gadgets through `/gadgetInstance`. |
| Offered when | The board is `DRAFT` or `PUBLISHED` and you have `board:edit` on it. For a dataset, you made it, or you have `board:edit` in its organization. For an endpoint, it is your organization's, and you have `org:manage` or `capability:manage`; one that came with a capability does not offer it. |

A link that is absent means the action is not allowed now, for you, in the board's current state. Do
not build the address yourself: follow the link the board offers.
