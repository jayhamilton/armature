## Area Chart

Visualizes trends over time as a filled, curved line per series — good for showing volume or magnitude changing across a sequence.

### Configuration

Days along the X axis written as `2026-12-01` show as Dec 1.


- **Title / Subtitle** — shown in the card header.
- **Say what the chart shows**: for a single line, writes its high point in a sentence above the chart, such as "Dec 9 was the high point, at 21.7, about 17 times a typical day.", and marks that point on the line. A typical point is the middle one of all the values. Several lines get no sentence. On for a new chart.
- **Names along the bottom** and **Scale down the side**: show or hide the names under the chart and the scale at its left (the X and Y axes).
- **Name the bottom axis** with **Bottom axis name**, and **Name the side axis** with **Side axis name**: show a name under the bottom axis or beside the side one, and set it.
- **Key for the colors** and **Key heading** — toggle the series legend and its heading. One series needs no legend, so none is shown.
- **Fade the color** (a gradient fill) — fades each series' fill toward the foot of the chart; without it the fill is one flat tint. A new area chart has it on.
- **Time slider underneath** — with eight or more points along the X axis, shows a strip under the chart with two sliders, **Show from** and **Show to**, that choose the first and last point drawn. The choice lasts while the board is open. On for a new chart.
- **Animate as it draws** — enables draw-in/transition animations.
- **Transparent background** (under **Card**): takes away the card's fill and shadow, so the gadget sits on the page while the gadgets around it keep their cards. See [Configure a gadget](../tasks/configure-a-gadget.md#make-one-gadgets-background-transparent).

### Chart Data

Edit **Values typed in (JSON)** directly as an array of series, each with a `name` and a `series` array of `{ name, value }` points along the X axis.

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
