---
title: Data sources and endpoints
description: Where a gadget's data comes from, fixed values, endpoints, and capability data views, and how it stays current.
topic: concept
---

# Data sources and endpoints

A gadget that shows data names a **data source**. There are three kinds you meet as a person:

| Kind | What it is | Set up by |
| --- | --- | --- |
| Manual | Values typed into the gadget's configuration as JSON | Anyone who may change the board |
| Endpoint | An HTTP address that answers JSON, read by the server for you | Defined on the Endpoints tab, chosen in a gadget |
| Capability data view | Data a capability offers, such as a fiber service's connection health | The capability; you pick its gadget type from the library |

The server reads an endpoint or a data view for you, with any key it needs, so your browser never holds a service's
credentials. Data that a service pushes arrives at once; other data is read again on a timer.

## Endpoints and tags

An **endpoint** has a name, an address, a description, and **tags**. A gadget offers, under **Choose a data source**,
the endpoints whose tags match its own. So tag an endpoint with the kinds of gadget that can draw it.

## When data does not come

A gadget with a data source never shows sample values. While the source does not answer, the gadget says why and offers
**Try again**. If it answered before, the gadget keeps those values and says that they are not up to date. The reasons are in [The data source did not answer](../problems/data-source-unavailable.md) and [The gadget's data source cannot be used](../problems/data-source-invalid.md).

## Related topics

- [Connect a gadget to data](../tasks/connect-a-gadget-to-data.md)
- [Define an endpoint](../tasks/define-an-endpoint.md)
- [Capabilities](capabilities.md)
