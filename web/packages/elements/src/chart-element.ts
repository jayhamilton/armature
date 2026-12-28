import { css, html, type CSSResultGroup, type PropertyValues } from "lit";
import { Chart, registerables, type ChartConfiguration } from "chart.js";
import { LIGHT, type ChartLook } from "./chart-config.js";
import { SUBJECTS } from "./gadget-look.js";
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

  private readonly themes = new MutationObserver(() => this.requestUpdate());
  private chart: Chart | undefined;
  private chartType: string | undefined;

  /**
   * The chart to draw for the current `config` and `data`. Any chart type: Chart.js types a configuration
   * by its chart type, and this class only hands it on.
   */
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  protected abstract chartConfiguration(): ChartConfiguration<any>;

  /** The page's colors and font where this chart is, which light and dark change. */
  protected look(): ChartLook {
    const style = getComputedStyle(this);
    const read = (name: string, fallback: string): string => style.getPropertyValue(name).trim() || fallback;
    return {
      subject: read("--app-subject", LIGHT.subject),
      palette: Array.from({ length: SUBJECTS }, (_, index) => read(`--app-subject-${index + 1}`, LIGHT.palette[index]!)),
      text: read("--app-text", LIGHT.text),
      quiet: read("--app-text-secondary", LIGHT.quiet),
      line: read("--app-border", LIGHT.line),
      surface: read("--app-surface", LIGHT.surface),
      font: style.fontFamily || LIGHT.font,
    };
  }

  override connectedCallback(): void {
    super.connectedCallback();
    this.themes.observe(document.body, { attributes: true, attributeFilter: ["class"] });
  }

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
    if (matchMedia("(prefers-reduced-motion: reduce)").matches) configuration.options = { ...configuration.options, animation: false };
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
    this.themes.disconnect();
    this.chart?.destroy();
    this.chart = undefined;
    super.disconnectedCallback();
  }
}
