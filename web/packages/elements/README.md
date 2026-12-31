# @armature/elements

Armature's built in gadgets as custom elements (ADR-0015, INC-04d), written once with
[Lit](https://lit.dev) and rendered unchanged by every host. Charts are drawn with
[Chart.js](https://www.chartjs.org), which replaces ngx-charts (Angular) and Recharts (React).

| `componentType` | Element | Data it takes |
| --- | --- | --- |
| `BarChartComponent` | `armature-bar-chart` | `[{ name, value }]` |
| `LineChartComponent` | `armature-line-chart` | `[{ name, series: [{ name, value }] }]`, or flat `[{ name, value }]` as one line |
| `AreaChartComponent` | `armature-area-chart` | as the line chart |
| `PieChartComponent` | `armature-pie-chart` | `[{ name, value }]` |
| `BubbleChartComponent` | `armature-bubble-chart` | `[{ name, series: [{ name, x, y, r }] }]` |
| `NumberCardComponent` | `armature-number-card` | `[{ name, value }]` |
| `StatisticComponent` | `armature-statistic` | `{ value, label?, change?, caption? }` or a bare value |
| `TableComponent` | `armature-table` | `[{ ...row }]` |
| `VideoComponent` | `armature-video` | none (`videoUrl`) |
| `IllustrationComponent` | `armature-illustration` | none (`illustration`) |

## The contract

- **Inputs are properties:** `config` (the gadget's property values by key) and `data` (its data
  source's value from `GET /gadgetInstance/{id}/data`, which wins over inline `chartData` or `tableData`).
- **The element is the gadget's body.** The card around it (title, configure, remove) is the host's.
- **Theming:** the hosts' `--app-*` custom properties, `--gadget-surface` (what the gadget sits on: its card, or the page when the card is transparent; set by the host's card, `--app-surface` when it is not), and `::part` (`canvas`, `tile`, `table`, ...).
- **Loading:** `defineGadgetElement(componentType)` imports the element's module (its own chunk) and
  resolves to its tag.

The text gadget stays in each host for now: its markdown needs a sanitizer the dependency policy does not
list yet.

```bash
npm ci && npm run build && npm test
```
