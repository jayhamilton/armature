import { css, html, nothing, type CSSResultGroup, type PropertyValues } from "lit";
import { Chart, registerables, type ChartConfiguration } from "chart.js";
import { LIGHT, type ChartLook } from "./chart-config.js";
import { SUBJECTS } from "./gadget-look.js";
import { GadgetElement } from "./gadget-element.js";
import { bool } from "./values.js";
import { follow, mark, readAll, readingLine, type Reading } from "./reading.js";
import { pointNote, valueLabels } from "./value-labels.js";

Chart.register(...registerables, readingLine, valueLabels, pointNote);

/**
 * A gadget drawn with Chart.js on one canvas. Subclasses say what to draw with `chartConfiguration()`;
 * this class creates the chart, replaces its data and options when `config` or `data` change, and
 * destroys it when the element leaves the page.
 */
export abstract class ChartElement extends GadgetElement {
  static override styles: CSSResultGroup = [
    GadgetElement.styles,
    css`
      .chart {
        display: flex;
        flex-direction: column;
        width: 100%;
        height: 100%;
      }
      /* What the chart shows, in one sentence above it, as a report would write it (SPEC-INC-21). The serif is the
         Report theme's headline face where a theme sets one. */
      .takeaway {
        margin: 0 0 10px;
        font-family: var(--app-font-headline, inherit);
        font-size: 15.5px;
        line-height: 1.4;
        color: var(--app-text, #17191a);
      }
      .canvas {
        position: relative;
        flex: 1;
        width: 100%;
        min-height: 120px;
      }
    `,
  ];

  /** Draws the chart again when dark mode or the theme changes (`<body>`'s class or `data-theme`, SPEC-INC-17). */
  private readonly themes = new MutationObserver(() => this.requestUpdate());
  private chart: Chart | undefined;
  private chartType: string | undefined;
  private unfollow: (() => void) | undefined;
  /** The name this chart is pointed at, so that moving within one day tells nobody again. */
  private pointedAt: string | undefined;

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
      edge: read("--app-border-strong", LIGHT.edge),
      surface: read("--app-surface", LIGHT.surface),
      font: style.fontFamily || LIGHT.font,
    };
  }

  override connectedCallback(): void {
    super.connectedCallback();
    this.unfollow = follow(this);
    this.themes.observe(document.body, { attributes: true, attributeFilter: ["class", "data-theme"] });
  }

  /** One chart on the page is pointed at (INC-16c): this one marks the same name, and tells its card the value. */
  read(name: string | undefined, pointedAt: boolean): void {
    // The chart under the pointer marks it itself, with a tooltip.
    if (!this.chart || pointedAt) return;
    const value = mark(this.chart, name);
    const detail: Reading | undefined = name !== undefined && value !== undefined ? { name, value } : undefined;
    this.dispatchEvent(new CustomEvent("armature-reading", { bubbles: true, detail }));
  }

  private onPointer(event: PointerEvent): void {
    const [nearest] = this.chart?.getElementsAtEventForMode(event, "index", { intersect: this.chartType !== "line" }, false) ?? [];
    const name = nearest && this.chart?.data.labels?.[nearest.index];
    this.point(typeof name === "string" ? name : undefined);
  }

  private point(name: string | undefined): void {
    if (name === this.pointedAt) return;
    this.pointedAt = name;
    readAll(name, this);
  }

  /** What the chart shows, written above it when Say what the chart shows is on; none by default (SPEC-INC-21). */
  protected takeaway(): string | undefined {
    return undefined;
  }

  private finding(): unknown {
    const sentence = bool(this.config, "chartFinding", true) ? this.takeaway() : undefined;
    return sentence ? html`<p class="takeaway" part="takeaway">${sentence}</p>` : nothing;
  }

  /** What a chart shows under its canvas, such as a line chart's timeline; nothing by default. */
  protected below(): unknown {
    return nothing;
  }

  override render() {
    return (
      this.misfit() ??
      html`<div class="chart">
        ${this.finding()}
        <div class="canvas" @pointermove=${this.onPointer} @pointerleave=${() => this.point(undefined)}><canvas part="canvas" role="img" aria-label=${String(this.config["title"] ?? "Chart")}></canvas></div>
        ${this.below()}
      </div>`
    );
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
    this.point(undefined);
    this.unfollow?.();
    this.chart?.destroy();
    this.chart = undefined;
    super.disconnectedCallback();
  }
}
