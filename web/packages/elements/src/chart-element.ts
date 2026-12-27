import { css, html, type CSSResultGroup, type PropertyValues } from "lit";
import { Chart, registerables, type ChartConfiguration } from "chart.js";
import { GadgetElement } from "./gadget-element.js";

Chart.register(...registerables);

/**
 * A gadget drawn with Chart.js on one canvas. Subclasses say what to draw with `chartConfiguration()`;
 * this class creates the chart, replaces its data and options when `config` or `data` change, and
 * destroys it when the element leaves the page.
 */
export abstract class ChartElement extends GadgetElement {
  static override styles: CSSResultGroup = [
    GadgetElement.styles,
    css`
      .canvas {
        position: relative;
        width: 100%;
        height: 100%;
        min-height: 120px;
      }
    `,
  ];

  private chart: Chart | undefined;
  private chartType: string | undefined;

  /**
   * The chart to draw for the current `config` and `data`. Any chart type: Chart.js types a configuration
   * by its chart type, and this class only hands it on.
   */
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  protected abstract chartConfiguration(): ChartConfiguration<any>;

  override render() {
    return this.misfit() ?? html`<div class="canvas"><canvas part="canvas" role="img" aria-label=${String(this.config["title"] ?? "Chart")}></canvas></div>`;
  }

  protected override updated(changed: PropertyValues): void {
    super.updated(changed);
    const canvas = this.renderRoot.querySelector("canvas");
    if (!canvas) {
      // The answer cannot be drawn, so the chart's canvas is gone.
      this.chart?.destroy();
      this.chart = undefined;
      return;
    }
    const configuration = this.chartConfiguration();
    if (this.chart && this.chartType === configuration.type) {
      this.chart.data = configuration.data;
      this.chart.options = configuration.options ?? {};
      this.chart.update();
    } else {
      this.chart?.destroy();
      this.chart = new Chart(canvas, configuration);
      this.chartType = configuration.type;
    }
  }

  override disconnectedCallback(): void {
    this.chart?.destroy();
    this.chart = undefined;
    super.disconnectedCallback();
  }
}
