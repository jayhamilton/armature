import { css, html, type CSSResultGroup } from "lit";
import { GadgetElement, define } from "../gadget-element.js";
import { bool, cell, source, table } from "../values.js";

const SAMPLE = [
  { Line: "Line A", Output: 1240, Defects: 12, Status: "Running" },
  { Line: "Line B", Output: 980, Defects: 31, Status: "Running" },
  { Line: "Line C", Output: 0, Defects: 0, Status: "Stopped" },
];

/** `armature-table`: rows of objects from the data source or `tableData`; columns from `tableColumns`. */
export class TableElement extends GadgetElement {
  static override styles: CSSResultGroup = [
    GadgetElement.styles,
    css`
      .scroll {
        height: 100%;
        overflow: auto;
      }
      table {
        width: 100%;
        border-collapse: collapse;
        font-size: 14px;
        font-variant-numeric: tabular-nums;
      }
      th,
      td {
        text-align: left;
        padding: 10px 12px;
        border-bottom: 1px solid var(--app-border, #e3e4e3);
      }
      tbody tr:last-child td {
        border-bottom: 0;
      }
      /* Numbers line up on the right, under their heading. */
      .number {
        text-align: right;
      }
      th {
        font-weight: 500;
        color: var(--app-text-secondary, #62686b);
        position: sticky;
        top: 0;
        /* Solid, to cover the rows scrolling under it, in the color of what the gadget sits on: its card, or the page
           when the card is transparent (--gadget-surface, set by the host's card). */
        background: var(--gadget-surface, var(--app-surface, #fff));
      }
      .dense th,
      .dense td {
        padding: 4px 8px;
      }
      .striped tbody tr:nth-child(even) {
        background: color-mix(in srgb, var(--app-surface-quiet, #eff0ef) 55%, transparent);
      }
    `,
  ];

  protected override readonly shape = "rows";

  override render() {
    const misfit = this.misfit();
    if (misfit) return misfit;
    const value = source(this.data, this.config, "tableData");
    const { columns, rows } = table(this.config, Array.isArray(value) ? value : SAMPLE);
    const numbers = new Set(columns.filter((column) => rows.some((row) => typeof row[column] === "number") && rows.every((row) => row[column] == null || typeof row[column] === "number")));
    const align = (column: string): string => (numbers.has(column) ? "number" : "");
    const numbered = bool(this.config, "showRowNumbers");
    const classes = [bool(this.config, "showStriped", true) ? "striped" : "", bool(this.config, "showDense") ? "dense" : ""].join(" ");
    return html`<div class="scroll">
      <table class=${classes} part="table">
        <thead>
          <tr>
            ${numbered ? html`<th>#</th>` : null}${columns.map((column) => html`<th class=${align(column)}>${column}</th>`)}
          </tr>
        </thead>
        <tbody>
          ${rows.map(
            (row, index) => html`<tr>
              ${numbered ? html`<td>${index + 1}</td>` : null}${columns.map((column) => html`<td class=${align(column)}>${cell(row[column])}</td>`)}
            </tr>`,
          )}
        </tbody>
      </table>
    </div>`;
  }
}

define("armature-table", TableElement);
