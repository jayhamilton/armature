---
title: Make a dataset
description: Choose what to take from a service's answer, count or add it up if you like, and save it under a name for gadgets to show.
topic: task
---

# Make a dataset

A **dataset** is a question you ask a service once and save under a name, such as *Open tickets by status*. After that,
anyone in your organization can pick it for a gadget, and the assistant can answer from it. You choose everything from
what the service answers, so you write no code.

## Before you start

- An administrator must have connected the service; see [Define an endpoint](define-an-endpoint.md).
- You must be signed in.

## Steps

1. Select **Settings** at the top of the screen and open the **Datasets** tab.
2. Choose the **Endpoint**. If the service has several addresses, add the **Path** to the one you want, such as
   `/issues?status=open`.
3. Select **Read**. Armature asks the service now.
4. If the answer has more than one list, choose the **List** to use.
5. Under **What to show**, choose one:

   | Choice | Gives | Drawn by |
   | --- | --- | --- |
   | Its rows, in a table | The fields you tick, with the column titles you type | Table |
   | A name and a number from each row | One bar, point, or slice for each row | Bar, Line, Area, and Pie Chart, Number Card, Table |
   | How many rows there are of each… | A count for each different value of a field | The same |
   | A total for each… | The sum of a number for each different value of a field | The same |
   | How many rows there are, as one number | One count | Statistic |
   | A total of all rows, as one number | One sum | Statistic |
   | One value from the answer | A single value outside the lists | Statistic |
   | A chart of it as it comes | The answer unchanged, when a chart can already draw it | The charts that fit |

6. Check the preview. It is drawn by the gadget itself, with the service's data.

   [![The Datasets tab: a name and a number from each row of the billing service, previewed as a bar chart](../images/make-a-dataset.png)](../images/make-a-dataset.png)

7. Enter a **Name**, and a **Description** if the name does not say enough. The assistant reads both.
8. Change **Read again every (seconds)** if a minute is too often or too seldom.
9. Select **Save dataset**.

## Result

The dataset is in the list below the form. [Pick it for a gadget](connect-a-gadget-to-data.md), or
[ask the assistant](ask-the-assistant.md) what it answers.

To change one, select **Edit**. Every gadget that shows it follows. To remove one, select **Delete** and confirm: gadgets
that show it then say that it is gone. You can change the datasets you made; an Org Admin can change everyone's.

## Good to know

- **Counts and totals cover what the service answers.** Many services send long lists in pages. Then only the page the
  dataset reads is counted. Ask the service for a larger page in the path, if it allows that, such as `?per_page=100`.
- **Everyone in your organization can use a dataset,** so read only what they may all see.
- Rows without a value for the field you group by are counted under *(none)*.
- Where Armature keeps its data in a database, datasets survive a restart. Without one, as in the demo, they do not.

## Related topics

- [Data sources and endpoints](../concepts/data-sources-and-endpoints.md)
- [Connect a gadget to data](connect-a-gadget-to-data.md)
- [Define an endpoint](define-an-endpoint.md)
