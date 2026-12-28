import { ChartElement } from "../chart-element.js";
import { pieChart, points } from "../chart-config.js";
import { define } from "../gadget-element.js";
import { source } from "../values.js";

const SAMPLE = [
  { name: "Hosting", value: 120 },
  { name: "Traffic", value: 35 },
  { name: "Servers", value: 15 },
];

/** `armature-pie-chart`: `{ name, value }` slices; a doughnut with `chartDoughnut`. */
export class PieChartElement extends ChartElement {
  protected override readonly shape = "points";

  protected override chartConfiguration() {
    const data = points(source(this.data, this.config, "chartData"));
    return pieChart(this.config, data.length > 0 ? data : SAMPLE, this.look());
  }
}

define("armature-pie-chart", PieChartElement);
