import { css, html, nothing, type CSSResultGroup } from "lit";
import { ChartElement } from "../chart-element.js";
import { categoriesOf, lineChart, lineTakeaway, seriesOf, showsTimeline, timelineWindow } from "../chart-config.js";
import { define } from "../gadget-element.js";
import { source, text, type Series } from "../values.js";

/** A sample for a gadget with no data yet, so it shows what it will look like. */
export const SAMPLE_SERIES = [
  { name: "This year", series: [{ name: "Jan", value: 12 }, { name: "Feb", value: 19 }, { name: "Mar", value: 15 }, { name: "Apr", value: 24 }] },
  { name: "Last year", series: [{ name: "Jan", value: 9 }, { name: "Feb", value: 14 }, { name: "Mar", value: 17 }, { name: "Apr", value: 18 }] },
];

/**
 * `armature-line-chart`: series, or flat `{ name, value }` rows as one line named after the gadget.
 *
 * With Show Timeline (`chartTimeline`, on unless turned off) and enough categories, a strip under the chart chooses the
 * first and last category to show: two sliders on one track, over a small line of the whole. The choice is this
 * screen's only; it starts again at the whole range when the categories change.
 */
export class LineChartElement extends ChartElement {
  static override styles: CSSResultGroup = [
    ChartElement.styles,
    css`
      .timeline {
        position: relative;
        flex: none;
        height: 28px;
        margin: 6px 4px 0;
      }
      .timeline svg {
        position: absolute;
        inset: 4px 0;
        width: 100%;
        height: 20px;
        overflow: visible;
      }
      .timeline .whole {
        fill: none;
        stroke: var(--app-text-secondary, #62686b);
        stroke-width: 1;
        opacity: 0.45;
      }
      .timeline .chosen {
        fill: var(--app-subject, #1a73e8);
        opacity: 0.12;
      }
      .timeline input {
        position: absolute;
        inset: 0;
        width: 100%;
        height: 100%;
        margin: 0;
        background: none;
        pointer-events: none;
        appearance: none;
        -webkit-appearance: none;
      }
      .timeline input::-webkit-slider-runnable-track {
        height: 100%;
        background: none;
      }
      .timeline input::-moz-range-track {
        height: 100%;
        background: none;
      }
      .timeline input::-webkit-slider-thumb {
        -webkit-appearance: none;
        width: 8px;
        height: 28px;
        border-radius: 3px;
        background: var(--app-subject, #1a73e8);
        cursor: ew-resize;
        pointer-events: auto;
      }
      .timeline input::-moz-range-thumb {
        width: 8px;
        height: 28px;
        border: 0;
        border-radius: 3px;
        background: var(--app-subject, #1a73e8);
        cursor: ew-resize;
        pointer-events: auto;
      }
      .timeline input:focus-visible {
        outline: 2px solid var(--app-subject, #1a73e8);
        outline-offset: 2px;
      }
    `,
  ];

  protected override readonly shape = "series";

  protected area = false;

  /** The first and last category shown, as indexes; `undefined` for the whole range. */
  private shown: { from: number; to: number; of: string } | undefined;

  /** The series as the data has them, before the timeline cuts them. */
  private series(): Series[] {
    const series = seriesOf(source(this.data, this.config, "chartData"), text(this.config, "title", "Value"));
    return series.length > 0 ? series : SAMPLE_SERIES;
  }

  /** The range shown, or the whole one when the categories are not those it was chosen for. */
  private range(categories: readonly string[]): { from: number; to: number } {
    const key = categories.join("\u0000");
    if (this.shown && this.shown.of === key) return this.shown;
    return { from: 0, to: categories.length - 1 };
  }

  protected override chartConfiguration() {
    const series = this.series();
    if (!showsTimeline(this.config, series)) return lineChart(this.config, series, this.area, this.look());
    const { from, to } = this.range(categoriesOf(series));
    return lineChart(this.config, timelineWindow(series, from, to), this.area, this.look());
  }

  protected override takeaway(): string | undefined {
    const series = seriesOf(source(this.data, this.config, "chartData"), text(this.config, "title", "Value"));
    return series.length > 0 ? lineTakeaway(series)?.text : undefined;
  }

  private choose(edge: "from" | "to", event: Event): void {
    const categories = categoriesOf(this.series());
    const { from, to } = this.range(categories);
    const value = Number((event.target as HTMLInputElement).value);
    // The two ends never cross: the one moved stops at the other.
    const next = edge === "from" ? { from: Math.min(value, to), to } : { from, to: Math.max(value, from) };
    (event.target as HTMLInputElement).value = String(edge === "from" ? next.from : next.to);
    this.shown = { ...next, of: categories.join("\u0000") };
    this.requestUpdate();
  }

  protected override below(): unknown {
    const series = this.series();
    if (!showsTimeline(this.config, series)) return nothing;
    const categories = categoriesOf(series);
    const last = categories.length - 1;
    const { from, to } = this.range(categories);
    // The whole of the first line, small, so the strip shows where the chosen part lies.
    const byName = new Map(series[0]?.series.map((point) => [point.name, point.value]));
    const values = categories.map((name) => byName.get(name));
    const known = values.filter((value): value is number => value !== undefined);
    const low = Math.min(...known);
    const high = Math.max(...known);
    const line = values
      .map((value, index) => (value === undefined ? undefined : `${(index / last) * 100},${high === low ? 10 : 20 - ((value - low) / (high - low)) * 20}`))
      .filter((point) => point !== undefined)
      .join(" ");
    return html`<div class="timeline" part="timeline">
      <svg viewBox="0 0 100 20" preserveAspectRatio="none" aria-hidden="true">
        <rect class="chosen" x=${(from / last) * 100} y="-4" width=${((to - from) / last) * 100} height="28"></rect>
        <polyline class="whole" points=${line} vector-effect="non-scaling-stroke"></polyline>
      </svg>
      <input type="range" min="0" max=${last} step="1" .value=${String(from)} aria-label="Show from" aria-valuetext=${categories[from] ?? ""}
        @input=${(event: Event) => this.choose("from", event)} />
      <input type="range" min="0" max=${last} step="1" .value=${String(to)} aria-label="Show to" aria-valuetext=${categories[to] ?? ""}
        @input=${(event: Event) => this.choose("to", event)} />
    </div>`;
  }
}

define("armature-line-chart", LineChartElement);
