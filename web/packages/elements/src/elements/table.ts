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
        font-size: 0.875rem;
      }
      th,
      td {
        text-align: left;
        padding: 10px 12px;
        border-bottom: 1px solid var(--app-border, #e0e0e0);
      }
      th {
        font-weight: 600;
        position: sticky;
        top: 0;
        background: var(--app-surface, #fff);
      }
      .dense th,
      .dense td {
        padding: 4px 8px;
      }
      .striped tbody tr:nth-child(even) {
        background: var(--app-brand-tint, #f5f7fb);
      }
    `,
  ];

  protected override readonly shape = "rows";

  override render() {
    const misfit = this.misfit();
    if (misfit) return misfit;
    const value = source(this.data, this.config, "tableData");
    const { columns, rows } = table(this.config, Array.isArray(value) ? value : SAMPLE);
    const numbered = bool(this.config, "showRowNumbers");
    const classes = [bool(this.config, "showStriped", true) ? "striped" : "", bool(this.config, "showDense") ? "dense" : ""].join(" ");
    return html`<div class="scroll">
      <table class=${classes} part="table">
        <thead>
          <tr>
            ${numbered ? html`<th>#</th>` : null}${columns.map((column) => html`<th>${column}</th>`)}
          </tr>
        </thead>
        <tbody>
          ${rows.map(
            (row, index) => html`<tr>
              ${numbered ? html`<td>${index + 1}</td>` : null}${columns.map((column) => html`<td>${cell(row[column])}</td>`)}
            </tr>`,
          )}
        </tbody>
      </table>
    </div>`;
  }
}

define("armature-table", TableElement);
