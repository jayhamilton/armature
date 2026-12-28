import { ChartElement } from "../chart-element.js";
import { lineChart, seriesOf } from "../chart-config.js";
import { define } from "../gadget-element.js";
import { source, text } from "../values.js";

/** A sample for a gadget with no data yet, so it shows what it will look like. */
export const SAMPLE_SERIES = [
  { name: "This year", series: [{ name: "Jan", value: 12 }, { name: "Feb", value: 19 }, { name: "Mar", value: 15 }, { name: "Apr", value: 24 }] },
  { name: "Last year", series: [{ name: "Jan", value: 9 }, { name: "Feb", value: 14 }, { name: "Mar", value: 17 }, { name: "Apr", value: 18 }] },
];

/** `armature-line-chart`: series, or flat `{ name, value }` rows as one line named after the gadget. */
export class LineChartElement extends ChartElement {
  protected override readonly shape = "series";

  protected area = false;

  protected override chartConfiguration() {
    const series = seriesOf(source(this.data, this.config, "chartData"), text(this.config, "title", "Value"));
    return lineChart(this.config, series.length > 0 ? series : SAMPLE_SERIES, this.area, this.look());
  }
}

define("armature-line-chart", LineChartElement);
