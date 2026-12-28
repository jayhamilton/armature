import { css, html, type CSSResultGroup } from "lit";
import { GadgetElement, define } from "../gadget-element.js";
import { bool, statistic, text, trend } from "../values.js";

const TREND_ICONS = { up: "trending_up", down: "trending_down", flat: "trending_flat" } as const;

/**
 * `armature-statistic`: one value with a label, a change, and a caption. A data source answers
 * `{ value, label?, change?, caption? }` (or a bare value); the properties fill in the rest.
 */
export class StatisticElement extends GadgetElement {
  static override styles: CSSResultGroup = [
    GadgetElement.styles,
    css`
      .statistic {
        display: flex;
        align-items: center;
        gap: 16px;
        height: 100%;
        box-sizing: border-box;
      }
      .icon {
        display: grid;
        place-items: center;
        width: 48px;
        height: 48px;
        flex-shrink: 0;
        border-radius: 10px;
        background: color-mix(in oklab, var(--app-subject, #1a73e8) 16%, transparent);
        color: var(--app-subject, #1a73e8);
      }
      .material-icons {
        font-family: "Material Icons";
        font-size: 26px;
        line-height: 1;
        font-feature-settings: "liga";
        -webkit-font-smoothing: antialiased;
      }
      .value {
        font-size: 29px;
        font-weight: 500;
        letter-spacing: -0.025em;
        line-height: 1.2;
        overflow-wrap: anywhere;
      }
      .label,
      .caption {
        color: var(--app-text-secondary, #62686b);
        font-size: 14px;
        line-height: 1.4;
      }
      .foot {
        display: flex;
        flex-wrap: wrap;
        align-items: center;
        gap: 2px 8px;
        margin-top: 2px;
        font-size: 13px;
      }
      .change {
        display: inline-flex;
        align-items: center;
        gap: 4px;
        font-weight: 500;
      }
      .change .material-icons { font-size: 17px; }
      .change[data-trend="up"] { color: var(--app-success, #0b7a55); }
      .change[data-trend="down"] { color: var(--app-error, #b3261e); }
      .change[data-trend="flat"] { color: var(--app-text-secondary, #62686b); }
      .caption { font-size: 13px; }
    `,
  ];

  protected override readonly shape = "statistic";

  private shown: string | undefined;

  protected override updated(): void {
    const value = this.renderRoot.querySelector(".value");
    const now = value?.textContent ?? undefined;
    if (this.shown !== undefined && now !== undefined && now !== this.shown) this.lightUp(value);
    this.shown = now;
  }

  override render() {
    const misfit = this.misfit();
    if (misfit) return misfit;
    const stat = statistic(this.config, this.data);
    const direction = trend(stat.change);
    return html`<div class="statistic" part="statistic">
      ${bool(this.config, "showIcon", true)
        ? html`<div class="icon"><span class="material-icons" aria-hidden="true">${text(this.config, "statIcon", "insights")}</span></div>`
        : null}
      <div>
        ${stat.label ? html`<div class="label">${stat.label}</div>` : null}
        <div class="value">${stat.value}</div>
        ${stat.change || stat.caption
          ? html`<div class="foot">
              ${stat.change
                ? html`<span class="change" data-trend=${direction}>
                    <span class="material-icons" aria-hidden="true">${TREND_ICONS[direction]}</span><span>${stat.change}</span>
                  </span>`
                : null}
              ${stat.caption ? html`<span class="caption">${stat.caption}</span>` : null}
            </div>`
          : null}
      </div>
    </div>`;
  }
}

define("armature-statistic", StatisticElement);
