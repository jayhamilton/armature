## Bubble Chart

Plots three dimensions of data at once: X position, Y position, and bubble size — good for spotting clusters or outliers across two measures.

### Configuration

- **Title / Subtitle** — shown in the card header.
- **Names along the bottom** and **Scale down the side**: show or hide the names under the chart and the scale at its left (the X and Y axes).
- **Name the bottom axis** with **Bottom axis name**, and **Name the side axis** with **Side axis name**: show a name under the bottom axis or beside the side one, and set it.
- **Key for the colors** and **Key heading** — toggle the series legend and its heading. One series needs no legend, so none is shown.
- **Min/Max Bubble Radius** — the smallest and largest a bubble can render, regardless of its underlying size value.
- **Transparent background** (under **Card**): takes away the card's fill and shadow, so the gadget sits on the page while the gadgets around it keep their cards. See [Configure a gadget](../tasks/configure-a-gadget.md#make-one-gadgets-background-transparent).

### Chart Data

Edit **Values typed in (JSON)** directly as an array of series, each with a `name` and a `series` array of points with `name`, `x`, `y`, and `r` (radius/size).

```json
[
  {
    "name": "Series 1",
    "series": [
      { "name": "Point A", "x": 10, "y": 45, "r": 12 },
      { "name": "Point B", "x": 25, "y": 20, "r": 20 }
    ]
  }
]
```

### Data Source

Choose a dataset to show live data instead of the values typed in. See [Connect a gadget to data](../tasks/connect-a-gadget-to-data.md).
