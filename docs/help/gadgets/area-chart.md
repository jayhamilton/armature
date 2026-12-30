## Area Chart

Visualizes trends over time as a filled, curved line per series — good for showing volume or magnitude changing across a sequence.

### Configuration

- **Title / Subtitle** — shown in the card header.
- **Show X Axis / Y Axis** — toggle the axis lines and ticks.
- **Show X/Y Axis Label** and **X/Y Axis Label** — toggle and set the text for each axis's label.
- **Show Legend** and **Legend Title** — toggle the series legend and its heading. One series needs no legend, so none is shown.
- **Gradient Fill** — fades each series' fill toward the foot of the chart; without it the fill is one flat tint. A new area chart has it on.
- **Show Timeline** — with eight or more points along the X axis, shows a strip under the chart with two sliders, **Show from** and **Show to**, that choose the first and last point drawn. The choice lasts while the board is open. On for a new chart.
- **Animations** — enables draw-in/transition animations.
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
