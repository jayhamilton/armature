## Pie Chart

Shows how a total splits into proportional slices — best for a small number of categories.

### Configuration

- **Title / Subtitle** — shown in the card header.
- **Names on the slices** — prints each slice's name and value next to it.
- **Fade the color** (a gradient fill) — paints each slice paler at the middle and full at its edge, instead of one flat color.
- **Doughnut shape** — renders as a ring with a hollow center instead of a solid disc.
- **Space between slices** — separates each slice slightly from the center.
- **Key for the colors** and **Key heading** — toggle the slice legend and its heading.
- **Transparent background** (under **Card**): takes away the card's fill and shadow, so the gadget sits on the page while the gadgets around it keep their cards. See [Configure a gadget](../tasks/configure-a-gadget.md#make-one-gadgets-background-transparent).

### Chart Data

Edit **Values typed in (JSON)** directly as an array of `{ name, value }` objects, one per slice.

```json
[
  { "name": "Category A", "value": 45 },
  { "name": "Category B", "value": 30 },
  { "name": "Category C", "value": 25 }
]
```

### Data Source

Choose a dataset to show live data instead of the values typed in. See [Connect a gadget to data](../tasks/connect-a-gadget-to-data.md).
