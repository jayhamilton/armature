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
        --stat-accent: var(--app-brand, #1565c0);
        display: flex;
        align-items: center;
        gap: 20px;
        height: 100%;
        padding: 0 8px;
        box-sizing: border-box;
      }
      .statistic[data-theme="success"] { --stat-accent: #2e7d32; }
      .statistic[data-theme="warning"] { --stat-accent: #ed6c02; }
      .statistic[data-theme="danger"] { --stat-accent: #c62828; }
      .statistic[data-theme="info"] { --stat-accent: #0277bd; }
      .statistic[data-theme="purple"] { --stat-accent: #6a1b9a; }
      .statistic[data-theme="teal"] { --stat-accent: #00796b; }
      .statistic[data-theme="neutral"] { --stat-accent: var(--app-text-secondary, #666); }
      .icon {
        display: flex;
        align-items: center;
        justify-content: center;
        width: 72px;
        height: 72px;
        flex-shrink: 0;
        border-radius: 50%;
        background-color: color-mix(in srgb, var(--stat-accent) 14%, transparent);
        color: var(--stat-accent);
      }
      .material-icons {
        font-family: "Material Icons";
        font-size: 38px;
        line-height: 1;
        font-feature-settings: "liga";
        -webkit-font-smoothing: antialiased;
      }
      .value {
        font-size: 2.6rem;
        font-weight: 600;
        line-height: 1.1;
        color: var(--stat-accent);
        overflow-wrap: anywhere;
      }
      .label {
        font-size: 0.95rem;
        font-weight: 500;
        margin-top: 4px;
      }
      .change {
        display: inline-flex;
        align-items: center;
        gap: 4px;
        margin-top: 6px;
        font-size: 0.85rem;
        font-weight: 500;
      }
      .change .material-icons { font-size: 18px; }
      .change[data-trend="up"] { color: #2e7d32; }
      .change[data-trend="down"] { color: #c62828; }
      .change[data-trend="flat"] { color: var(--app-text-secondary, #666); }
      .caption {
        font-size: 0.8rem;
        color: var(--app-text-secondary, #666);
        margin-top: 4px;
      }
    `,
  ];

  protected override readonly shape = "statistic";

  override render() {
    const misfit = this.misfit();
    if (misfit) return misfit;
    const stat = statistic(this.config, this.data);
    const direction = trend(stat.change);
    return html`<div class="statistic" data-theme=${text(this.config, "statTheme", "brand")} part="statistic">
      ${bool(this.config, "showIcon", true)
        ? html`<div class="icon"><span class="material-icons" aria-hidden="true">${text(this.config, "statIcon", "insights")}</span></div>`
        : null}
      <div>
        <div class="value">${stat.value}</div>
        ${stat.label ? html`<div class="label">${stat.label}</div>` : null}
        ${stat.change
          ? html`<div class="change" data-trend=${direction}>
              <span class="material-icons" aria-hidden="true">${TREND_ICONS[direction]}</span><span>${stat.change}</span>
            </div>`
          : null}
        ${stat.caption ? html`<div class="caption">${stat.caption}</div>` : null}
      </div>
    </div>`;
  }
}

define("armature-statistic", StatisticElement);
