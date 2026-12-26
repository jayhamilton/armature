---
title: Connect a gadget to data
description: Point a chart at an endpoint so it shows live data instead of values typed in.
topic: task
---

# Connect a gadget to data

A chart can show values you type in (**Manual**) or data the server reads from an endpoint. Today the **Bar Chart**
offers the choice; other built in gadgets take manual values, and capability gadgets come with their data already
connected.

## Before you start

The endpoint must exist and share a tag with the gadget. An administrator defines endpoints; see
[Define an endpoint](define-an-endpoint.md).

## Steps

1. [Configure](configure-a-gadget.md) the gadget and open its **Data** tab.
2. Select **Choose a data source** beside **Data Source**.
3. Choose an endpoint from the list, or **Manual** to type values in. If the list says *No endpoints match this
   gadget's tags yet*, no endpoint shares a tag with this gadget.
4. Select **Save**.

The server now reads the endpoint for the gadget and redraws it when the data changes.

## Related topics

- [Data sources and endpoints](../concepts/data-sources-and-endpoints.md)
- [Bar Chart](../gadgets/bar-chart.md)
