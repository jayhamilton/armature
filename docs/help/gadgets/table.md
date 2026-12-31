## Table

Displays rows of tabular data.

Field names in the data become headings a person would write: `unitPrice` and `unit_price` show as Unit price, and capitals such as CPU stay. A column of states, such as `running` and `removed`, shows each as a small label: green for one that is well (running, active, healthy, and the like), red for one that is not (stopped, failed, down), gray otherwise. A column counts as states when it is called state, status, or health, or holds at most three different single lower case words.

### Configuration

- **Title / Subtitle** — shown in the card header.
- **Columns to show** — comma-separated list of column keys to show, in order. Leave blank to show every column found in the data.
- **Most rows to show** — limits how many rows render (0 = show all).
- **Shade every other row** — alternates row background color for readability.
- **Compact rows** — reduces row height/padding to fit more rows on screen.
- **Number the rows** — adds a leading row-index column.
- **Transparent background** (under **Card**): takes away the card's fill and shadow, so the gadget sits on the page while the gadgets around it keep their cards. See [Configure a gadget](../tasks/configure-a-gadget.md#make-one-gadgets-background-transparent).

### Table Data

Edit **Rows typed in (JSON)** as an array of plain objects — each object's keys become the table's columns.

```json
[
  { "name": "Widget A", "units": 120, "region": "West" },
  { "name": "Widget B", "units": 85, "region": "East" }
]
```

### Data Source

Choose a dataset to show live data instead of the values typed in. See [Connect a gadget to data](../tasks/connect-a-gadget-to-data.md).
