---
title: Data sources and endpoints
description: Where a gadget's data comes from, fixed values, datasets made from a service's answers, and capability data views, and how it stays current.
topic: concept
---

# Data sources and endpoints

A gadget that shows data names a **data source**. There are three kinds you meet as a person:

| Kind | What it is | Set up by |
| --- | --- | --- |
| Manual | Values typed into the gadget's configuration as JSON | Anyone who may change the board |
| Dataset | Something a service answers, saved under a name | Anyone who may make boards, on the Datasets tab |
| Capability data view | Data a capability offers, such as a hosting service's view of a site's health | The capability; you pick its gadget type from the library |

The server reads a dataset or a data view for you, with any key it needs, so your browser never holds a service's
credentials. Data that a service pushes arrives at once; other data is read again on a timer.

## Endpoints and datasets

Bringing your own data has three steps, usually by different people:

1. An administrator connects a service once. That is an **endpoint**: a name, an address, and the key it needs.
   The first time, they also approve the service's host.
2. Someone who knows the data makes **datasets** from it, such as *Open tickets by status*: which part of the answer to
   show, and whether to count it, add it up, or group it.
3. Everyone else picks a dataset for a gadget, or asks the assistant about it.

Armature keeps the question, not the data: each time, the service answers again. A gadget offers, under **Choose a data
source**, the datasets it can draw. Endpoints and datasets belong to your organization, and other organizations do not see
them.

## When data does not come

A gadget with a data source never shows sample values. While the source does not answer, the gadget says why and offers
**Try again**. If it answered before, the gadget keeps those values and says that they are not up to date. The reasons are in [The data source did not answer](../problems/data-source-unavailable.md) and [The gadget's data source cannot be used](../problems/data-source-invalid.md).

## Related topics

- [Connect a gadget to data](../tasks/connect-a-gadget-to-data.md)
- [Make a dataset](../tasks/make-a-dataset.md)
- [Define an endpoint](../tasks/define-an-endpoint.md)
- [Capabilities](capabilities.md)
