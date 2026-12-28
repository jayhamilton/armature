import { css, html, type CSSResultGroup } from "lit";
import { GadgetElement, define } from "../gadget-element.js";
import { PALETTE } from "../chart-config.js";
import { SUBJECTS } from "../gadget-look.js";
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
        gap: 10px;
        height: 100%;
      }
      .tile {
        display: flex;
        flex-direction: column;
        justify-content: center;
        border-radius: 8px;
        padding: 10px 16px;
        min-height: 0;
        min-width: 0;
      }
      .value {
        font-size: 27px;
        font-weight: 500;
        letter-spacing: -0.025em;
        line-height: 1.25;
        overflow-wrap: anywhere;
      }
      .name {
        font-size: 14px;
        color: var(--app-text-secondary, #62686b);
      }
    `,
  ];

  protected override readonly shape = "points";

  /** Each tile's value by its name, as last drawn. */
  private shown = new Map<string, string>();

  protected override updated(): void {
    const before = this.shown;
    this.shown = new Map();
    for (const tile of this.renderRoot.querySelectorAll(".tile")) {
      const name = tile.querySelector(".name")?.textContent ?? "";
      const value = tile.querySelector(".value")!;
      this.shown.set(name, value.textContent ?? "");
      if (before.has(name) && before.get(name) !== value.textContent) this.lightUp(value);
    }
  }

  override render() {
    const misfit = this.misfit();
    if (misfit) return misfit;
    const data = points(source(this.data, this.config, "chartData"));
    const tiles = data.length > 0 ? data : SAMPLE;
    const card = text(this.config, "chartCardColor");
    const band = text(this.config, "chartBandColor");
    const ink = text(this.config, "chartTextColor");
    // Colors a person chose win; otherwise each figure has a tint of its own.
    const look = (index: number): string => {
      const subject = `var(--app-subject-${(index % SUBJECTS) + 1}, ${PALETTE[index % SUBJECTS]})`;
      return [
        `background: ${card || `color-mix(in oklab, ${subject} 13%, transparent)`}`,
        band ? `border-bottom: 4px solid ${band}` : "",
        ink ? `color: ${ink}; --app-text-secondary: ${ink}` : "",
      ].join("; ");
    };
    return html`<div class="grid" style="grid-template-columns: repeat(${Math.min(tiles.length || 1, 2)}, minmax(0, 1fr))">
      ${tiles.map(
        (tile, index) => html`<div class="tile" part="tile" style=${look(index)}>
          <div class="name">${tile.name}</div>
          <div class="value">${tile.value.toLocaleString()}</div>
        </div>`,
      )}
    </div>`;
  }
}

define("armature-number-card", NumberCardElement);
