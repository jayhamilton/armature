import { ChartElement } from "../chart-element.js";
import { barChart, barTakeaway, points } from "../chart-config.js";
import { define } from "../gadget-element.js";
import { source } from "../values.js";

const SAMPLE = [
  { name: "Germany", value: 40632 },
  { name: "United States", value: 50000 },
  { name: "France", value: 36745 },
  { name: "United Kingdom", value: 36240 },
];

/** `armature-bar-chart`: `{ name, value }` rows from the data source or `chartData`. */
export class BarChartElement extends ChartElement {
  protected override readonly shape = "points";

  protected override chartConfiguration() {
    const data = points(source(this.data, this.config, "chartData"));
    return barChart(this.config, data.length > 0 ? data : SAMPLE, this.look());
  }

  protected override takeaway(): string | undefined {
    const data = points(source(this.data, this.config, "chartData"));
    return data.length > 0 ? barTakeaway(data) : undefined;
  }
}

define("armature-bar-chart", BarChartElement);
