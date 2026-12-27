---
title: Connect a gadget to data
description: Pick a dataset for a chart, table, or number so it shows live data instead of values typed in.
topic: task
---

# Connect a gadget to data

A chart, a table, a **Number Card**, or a **Statistic** can show values you type in (**Manual**) or a
**dataset**: something a service answers, saved under a name. A capability's gadgets come with their data already connected, so they offer no choice.

## Before you start

There must be a dataset the gadget can draw; see [Make a dataset](make-a-dataset.md).

## Steps

1. [Configure](configure-a-gadget.md) the gadget and find **Data Source**.
2. Select **Choose a data source** beside it.
3. Choose a dataset, or **Manual** to type values in. The list holds the datasets this gadget can draw. If it says *No
   dataset fits this gadget yet*, make one or choose another gadget.

   [![The data source list open in the Configure panel, offering Manual and the dataset Charges this month](../images/choose-a-data-source.png)](../images/choose-a-data-source.png)

4. Select **Save**.

The server now reads the dataset for the gadget, again and again as often as the dataset says, and redraws it when the
data changes. An endpoint you chose before there were datasets keeps working.

## What each gadget can draw

The list of datasets says which gadgets can draw each. They draw:

| Gadget | Draws |
| --- | --- |
| Bar, Line, Area, and Pie Chart, Number Card | A list of rows, each with a `name` and a `value` that is a number |
| Bubble Chart | A list of groups, each with a `name` and a `series` of points with `x`, `y`, and `r` |
| Table | Any list of rows |
| Statistic | One value, or an object with a `value` |

## If you do not see your data

- **The answer does not fit this gadget:** choose another gadget, such as a Table, or change the dataset.
- **A reason the data source did not answer:** select **Try again**. If it goes on, tell whoever made the dataset.
- **Not up to date:** the source answered before and does not now. The gadget keeps its last values until it does.

## Related topics

- [Make a dataset](make-a-dataset.md)
- [Data sources and endpoints](../concepts/data-sources-and-endpoints.md)
- [Bar Chart](../gadgets/bar-chart.md)
