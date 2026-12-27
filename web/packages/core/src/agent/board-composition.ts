import { ProblemError, readProblem } from "../problem/problem.js";

/**
 * A board composition as the backend sends it (SPEC-INC-03, 03a): a whole board the assistant proposed,
 * its diff in `changes`, and the links that say what the person may do with it now.
 */
export interface BoardCompositionResource {
  readonly id: string;
  readonly href: string;
  readonly state: "PROPOSED" | "APPLIED" | "REJECTED" | "UNDONE";
  readonly newBoard: boolean;
  readonly board?: { readonly id: string; readonly href: string };
  readonly proposal: { readonly title: string; readonly description?: string };
  readonly changes: readonly BoardChange[];
  readonly _links?: Readonly<Record<string, unknown>>;
}

/** One line of a composition's diff. */
export interface BoardChange {
  readonly op: string;
  readonly row?: string;
  readonly gadget?: string;
  readonly title?: string;
  readonly from?: unknown;
  readonly to?: unknown;
}

/** What a person can do with a composition: one per link it offers. */
export type CompositionAction = "apply" | "reject" | "undo";

const ACTIONS: readonly CompositionAction[] = ["apply", "reject", "undo"];

/** The actions the composition's links offer now; never decided from its state (ADR-0004). */
export function compositionActions(composition: BoardCompositionResource): CompositionAction[] {
  return ACTIONS.filter((action) => hrefOf(composition, `arm:${action}`) !== undefined);
}

const COLUMNS: Readonly<Record<string, string>> = {
  one_col: "one column",
  one_col_full: "one column",
  two_col_equal: "two equal columns",
  two_col_narrow_wide: "two columns, one third then two thirds",
  two_col_wide_narrow: "two columns, two thirds then one third",
  three_col_equal: "three equal columns",
  masonry: "four equal columns",
};

/** A diff line in plain words, for the panel: "Adds Revenue", "Changes a row to three equal columns". */
export function describeChange(change: BoardChange): string {
  const name = change.title ? `"${change.title}"` : "a gadget";
  const layout = (value: unknown) => COLUMNS[String(value)] ?? String(value);
  switch (change.op) {
    case "retitleBoard":
      return `Renames the board to "${String(change.to)}"`;
    case "describeBoard":
      return "Changes the board's description";
    case "addRow":
      return `Adds a row with ${layout(change.to)}`;
    case "changeRowLayout":
      return `Changes a row to ${layout(change.to)}`;
    case "changeRowWidth":
      return change.to ? `Makes a row ${String(change.to)} width` : "Makes a row as wide as the board";
    case "removeRow":
      return "Removes a row and everything in it";
    case "addGadget":
      return `Adds ${name}`;
    case "moveGadget":
      return `Moves ${name}`;
    case "changeGadget":
      return `Changes ${name}`;
    case "removeGadget":
      return `Removes ${name}`;
    default:
      return change.op;
  }
}

export interface CompositionClientOptions {
  /** Where the backend is; `""` behind the host's own proxy. */
  readonly baseUrl: string;
  /** Headers for a request, by method: the session's CSRF token on a change. */
  readonly headers?: (method: string) => Record<string, string>;
  readonly fetch?: typeof fetch;
}

/**
 * Reads a composition and takes the transitions its links offer, as the signed in person.
 *
 * @throws ProblemError for a refusal, such as `composition-out-of-date`
 */
export class CompositionClient {
  constructor(private readonly options: CompositionClientOptions) {}

  async load(href: string): Promise<BoardCompositionResource> {
    return this.send("GET", href);
  }

  /** Follows the composition's own link for the action; refuses one the links do not offer. */
  async take(composition: BoardCompositionResource, action: CompositionAction): Promise<BoardCompositionResource> {
    const href = hrefOf(composition, `arm:${action}`);
    if (!href) {
      throw new Error(`The composition offers no ${action} now.`);
    }
    return this.send("POST", href);
  }

  private async send(method: string, href: string): Promise<BoardCompositionResource> {
    const doFetch = this.options.fetch ?? globalThis.fetch.bind(globalThis);
    const response = await doFetch(`${this.options.baseUrl}${href}`, {
      method,
      headers: { Accept: "application/json", ...this.options.headers?.(method) },
      credentials: "same-origin",
    });
    if (!response.ok) {
      throw new ProblemError(await readProblem(response));
    }
    return (await response.json()) as BoardCompositionResource;
  }
}

function hrefOf(composition: BoardCompositionResource, relation: string): string | undefined {
  const link = composition._links?.[relation] as { href?: string } | undefined;
  return link?.href;
}
