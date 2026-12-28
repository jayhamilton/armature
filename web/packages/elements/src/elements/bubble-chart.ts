import { ChartElement } from "../chart-element.js";
import { bubbleChart, bubbles } from "../chart-config.js";
import { define } from "../gadget-element.js";
import { source } from "../values.js";

const SAMPLE = [
  { name: "North", series: [{ name: "Q1", x: 10, y: 30, r: 15 }, { name: "Q2", x: 20, y: 45, r: 25 }] },
  { name: "South", series: [{ name: "Q1", x: 15, y: 20, r: 10 }, { name: "Q2", x: 30, y: 35, r: 20 }] },
];

/** `armature-bubble-chart`: `{ name, series: [{ name, x, y, r }] }`. */
export class BubbleChartElement extends ChartElement {
  protected override readonly shape = "bubbles";

  protected override chartConfiguration() {
    const data = bubbles(source(this.data, this.config, "chartData"));
    return bubbleChart(this.config, data.length > 0 ? data : SAMPLE, this.look());
  }
}

define("armature-bubble-chart", BubbleChartElement);
