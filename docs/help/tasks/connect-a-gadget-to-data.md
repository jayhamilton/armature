---
title: Connect a gadget to data
description: Point a chart, table, or number at an endpoint so it shows live data instead of values typed in.
topic: task
---

# Connect a gadget to data

A chart, a table, a **Number Card**, or a **Statistic** can show values you type in (**Manual**) or data the server reads
from an endpoint. A capability's gadgets come with their data already connected, so they offer no choice.

## Before you start

The endpoint must exist and share a tag with the gadget. An administrator defines endpoints; see
[Define an endpoint](define-an-endpoint.md).

## Steps

1. [Configure](configure-a-gadget.md) the gadget and find **Data Source**.
2. Select **Choose a data source** beside it.
3. Choose an endpoint from the list, or **Manual** to type values in. If the list says *No endpoints match this
   gadget's tags yet*, no endpoint shares a tag with this gadget.
4. Select **Save**.

The server now reads the endpoint for the gadget and redraws it when the data changes.

## What each gadget can draw

The answer must be JSON in the shape the gadget draws. **Test**, where the endpoint is defined, says which gadgets fit.

| Gadget | Draws |
| --- | --- |
| Bar, Line, Area, and Pie Chart, Number Card | A list of rows, each with a `name` and a `value` that is a number |
| Bubble Chart | A list of groups, each with a `name` and a `series` of points with `x`, `y`, and `r` |
| Table | Any list of rows |
| Statistic | One value, or an object with a `value` |

## If you do not see your data

- **The answer does not fit this gadget:** choose another gadget, such as a Table, or another endpoint.
- **A reason the data source did not answer:** select **Try again**. If it goes on, tell whoever defined the endpoint.
- **Not up to date:** the source answered before and does not now. The gadget keeps its last values until it does.

## Related topics

- [Data sources and endpoints](../concepts/data-sources-and-endpoints.md)
- [Bar Chart](../gadgets/bar-chart.md)
