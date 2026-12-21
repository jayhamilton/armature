---
title: "arm:data"
description: "A gadget's data, read from its data source."
---

# arm:data

A gadget instance's data, fetched from its data source on the server and shaped for the gadget.

| | |
| --- | --- |
| Method | `GET` |
| Address | `/gadgetInstance/{id}/data` (the link's `href`) |
| Offered when | The gadget has a data source (`properties.dataSource`). Reading it needs what reading the gadget needs. |

The answer is a `GadgetData` resource: `value` is the data, `dataSource` says its `@type` and `updateMode`, and the `ETag` changes only when the value does, so `If-None-Match` answers `304` when nothing changed. A source that cannot be used answers `data-source-invalid`; one that does not answer, `data-source-unavailable`.
