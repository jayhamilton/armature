import { css, html, type CSSResultGroup } from "lit";
import { GadgetElement, define } from "../gadget-element.js";
import { bool, cell, source, table } from "../values.js";

const SAMPLE = [
  { Line: "Line A", Output: 1240, Defects: 12, Status: "Running" },
  { Line: "Line B", Output: 980, Defects: 31, Status: "Running" },
  { Line: "Line C", Output: 0, Defects: 0, Status: "Stopped" },
];

/** Look prototype: a field name as a heading a person would write, such as `unitPrice` as "Unit price". */
function heading(column: string): string {
  const words = column.replace(/([a-z0-9])([A-Z])/g, "$1 $2").replace(/[_-]+/g, " ").trim().toLowerCase();
  return words.charAt(0).toUpperCase() + words.slice(1);
}

const GOOD = new Set(["running", "active", "up", "ok", "good", "healthy", "online", "on", "open", "done", "passed"]);
const BAD = new Set(["down", "failed", "error", "stopped", "offline", "critical", "blocked"]);

/** Look prototype: a column of a few one word states (running, removed) is drawn as colored labels. */
function isState(column: string, rows: readonly Record<string, unknown>[]): boolean {
  const values = rows.map((row) => row[column]).filter((value) => value != null);
  if (values.length === 0 || !values.every((value) => typeof value === "string" && /^[a-z]{2,12}$/i.test(value))) return false;
  // A named state column, or plain lower case words (a raw value, not a name a person typed such as "Web").
  return /^(state|status|health)$/i.test(column) || (new Set(values).size <= 3 && values.every((value) => /^[a-z]+$/.test(value as string)));
}

function stateLabel(value: unknown) {
  const word = cell(value);
  const kind = GOOD.has(word.toLowerCase()) ? "good" : BAD.has(word.toLowerCase()) ? "bad" : "";
  return html`<span class="pill ${kind}">${word.charAt(0).toUpperCase() + word.slice(1)}</span>`;
}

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
      /* Look prototype: a state reads as a small colored label, not a raw word. */
      .pill {
        display: inline-flex;
        align-items: center;
        gap: 6px;
        padding: 2px 10px 2px 8px;
        border-radius: 999px;
        font-size: 13px;
        background: color-mix(in srgb, var(--app-text-secondary, #62686b) 14%, transparent);
        color: var(--app-text, #17191a);
      }
      .pill::before {
        content: "";
        width: 7px;
        height: 7px;
        border-radius: 50%;
        background: var(--app-text-secondary, #62686b);
      }
      .pill.good::before {
        background: var(--app-status-good, #0f9a6c);
      }
      .pill.good {
        background: color-mix(in srgb, var(--app-status-good, #0f9a6c) 14%, transparent);
      }
      .pill.bad::before {
        background: var(--app-status-bad, #b3261e);
      }
      th {
        font-size: 13px;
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
    const states = new Set(columns.filter((column) => !numbers.has(column) && isState(column, rows)));
    const numbered = bool(this.config, "showRowNumbers");
    const classes = [bool(this.config, "showStriped", true) ? "striped" : "", bool(this.config, "showDense") ? "dense" : ""].join(" ");
    return html`<div class="scroll">
      <table class=${classes} part="table">
        <thead>
          <tr>
            ${numbered ? html`<th>#</th>` : null}${columns.map((column) => html`<th class=${align(column)}>${heading(column)}</th>`)}
          </tr>
        </thead>
        <tbody>
          ${rows.map(
            (row, index) => html`<tr>
              ${numbered ? html`<td>${index + 1}</td>` : null}${columns.map((column) => html`<td class=${align(column)}>${states.has(column) ? stateLabel(row[column]) : cell(row[column])}</td>`)}
            </tr>`,
          )}
        </tbody>
      </table>
    </div>`;
  }
}

define("armature-table", TableElement);
