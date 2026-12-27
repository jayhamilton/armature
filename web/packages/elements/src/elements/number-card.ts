import { css, html, type CSSResultGroup } from "lit";
import { GadgetElement, define } from "../gadget-element.js";
import { PALETTE } from "../chart-config.js";
import { points, source, text } from "../values.js";

const SAMPLE = [
  { name: "Revenue", value: 312000 },
  { name: "Units", value: 1540 },
  { name: "Customers", value: 248 },
  { name: "Returns", value: 12 },
];

/** `armature-number-card`: one tile per `{ name, value }`, two to a row. */
export class NumberCardElement extends GadgetElement {
  static override styles: CSSResultGroup = [
    GadgetElement.styles,
    css`
      .grid {
        display: grid;
        gap: 12px;
        height: 100%;
      }
      .tile {
        display: flex;
        flex-direction: column;
        justify-content: center;
        align-items: center;
        border-radius: 6px;
        padding: 12px;
        min-height: 0;
        border-bottom: 4px solid;
      }
      .value {
        font-size: 1.9rem;
        font-weight: 600;
        line-height: 1.1;
      }
      .name {
        font-size: 0.85rem;
        opacity: 0.75;
        margin-top: 4px;
        text-align: center;
      }
    `,
  ];

  protected override readonly shape = "points";

  override render() {
    const misfit = this.misfit();
    if (misfit) return misfit;
    const data = points(source(this.data, this.config, "chartData"));
    const tiles = data.length > 0 ? data : SAMPLE;
    const card = text(this.config, "chartCardColor", "var(--app-brand-tint, #eef3fb)");
    const band = text(this.config, "chartBandColor");
    const ink = text(this.config, "chartTextColor", "inherit");
    return html`<div class="grid" style="grid-template-columns: repeat(${Math.min(tiles.length || 1, 2)}, 1fr)">
      ${tiles.map(
        (tile, index) => html`<div
          class="tile"
          part="tile"
          style="background: ${card}; border-bottom-color: ${band || PALETTE[index % PALETTE.length]}; color: ${ink}"
        >
          <div class="value">${tile.value.toLocaleString()}</div>
          <div class="name">${tile.name}</div>
        </div>`,
      )}
    </div>`;
  }
}

define("armature-number-card", NumberCardElement);
