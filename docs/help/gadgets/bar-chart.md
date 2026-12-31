## Bar Chart

Visualizes categorical data as vertical bars, one series per group.

### Configuration

Names under the bars that are too long for one line are written on two, rather than turned on their side.


- **Title / Subtitle** — shown in the card header.
- **Say what the chart shows**: writes the finding in a sentence above the chart, such as "Website hosting is nearly half of the total, at 47%.", and draws the leading bar in the gadget's color and the others in a quiet gray, so the eye goes to it. The sentence names the leader and its share of the total. On for a new chart; turn it off for bars that all matter alike.
- **Names along the bottom** and **Scale down the side**: show or hide the names under the chart and the scale at its left (the X and Y axes).
- **Name the bottom axis** with **Bottom axis name**, and **Name the side axis** with **Side axis name**: show a name under the bottom axis or beside the side one, and set it.
- **Key for the colors** and **Key heading** — have no effect here: the names under the bars say what each one is, and all have the gadget's color.
- **Fade the color** (a gradient fill) — paints each bar full at the top and fading toward its foot, instead of one flat color.
- **Rounder corners** — rounds the top corners of each bar more.
- **Values on the bars** — prints each bar's value above it. The scale at the side then goes, since the values say the same.
- **Transparent background** (under **Card**): takes away the card's fill and shadow, so the gadget sits on the page while the gadgets around it keep their cards. See [Configure a gadget](../tasks/configure-a-gadget.md#make-one-gadgets-background-transparent).

### Chart Data

Edit **Values typed in (JSON)** directly as an array of series, each with a `name` and a `series` array of `{ name, value }` points — one entry per category on the X axis.

```json
[
  {
    "name": "Series 1",
    "series": [
      { "name": "Mon", "value": 320 },
      { "name": "Tue", "value": 730 }
    ]
  }
]
```

### Data Source

Choose a dataset to show live data instead of the values typed in. See [Connect a gadget to data](../tasks/connect-a-gadget-to-data.md).
