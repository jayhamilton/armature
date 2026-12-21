import { LineChartElement } from "./line-chart.js";
import { define } from "../gadget-element.js";

/** `armature-area-chart`: a line chart with the area under each line filled. */
export class AreaChartElement extends LineChartElement {
  constructor() {
    super();
    this.area = true;
  }
}

define("armature-area-chart", AreaChartElement);
