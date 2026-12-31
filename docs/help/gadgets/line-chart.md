## Line Chart

Visualizes trends across multiple series as smooth connected lines — good for comparing several sequences over the same range.

### Configuration

Days along the X axis written as `2026-12-01` show as Dec 1.


- **Title / Subtitle** — shown in the card header.
- **Say what the chart shows**: for a single line, writes its high point in a sentence above the chart, such as "Dec 9 was the high point, at 21.7, about 17 times a typical day.", and marks that point on the line. A typical point is the middle one of all the values. Several lines get no sentence. On for a new chart.
- **Show X Axis / Y Axis** — toggle the axis lines and ticks.
- **Show X/Y Axis Label** and **X/Y Axis Label** — toggle and set the text for each axis's label.
- **Show Legend** and **Legend Title** — toggle the series legend and its heading. One series needs no legend, so none is shown.
- **Show Timeline** — with eight or more points along the X axis, shows a strip under the chart with two sliders, **Show from** and **Show to**, that choose the first and last point drawn. The choice lasts while the board is open. On for a new chart.
- **Animations** — enables draw-in/transition animations.

> **Note:** a single line is filled faintly under it. Several lines are not, because the fills would lie over each other: use an Area Chart for that.
- **Transparent background** (under **Card**): takes away the card's fill and shadow, so the gadget sits on the page while the gadgets around it keep their cards. See [Configure a gadget](../tasks/configure-a-gadget.md#make-one-gadgets-background-transparent).

### Chart Data

Edit **Chart Data (JSON)** directly as an array of series, each with a `name` and a `series` array of `{ name, value }` points along the X axis.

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
