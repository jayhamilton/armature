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
  // A renamed gadget is named as the person knows it; the new title is one of its changed fields.
  const known = change.op === "changeGadget" ? (contentsOf(change.from)?.title ?? change.title) : change.title;
  const name = known ? `"${known}"` : "a gadget";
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

/** One field a `changeGadget` line changes, before and after, in words. */
export interface FieldChange {
  readonly label: string;
  readonly from: string;
  readonly to: string;
}

interface GadgetContents {
  readonly title?: string;
  readonly properties?: {
    readonly gadget?: { readonly propertyPages?: readonly { readonly properties?: readonly GadgetField[] }[] };
  };
}

interface GadgetField {
  readonly key: string;
  readonly label?: string;
  readonly value?: unknown;
}

/**
 * What a `changeGadget` line changes, field by field, so a person sees the words and not only the gadget's
 * name (INC-15a). Only words, numbers, and switches; empty for any other line.
 */
export function describeFields(change: BoardChange): FieldChange[] {
  if (change.op !== "changeGadget") return [];
  const before = contentsOf(change.from);
  const after = contentsOf(change.to);
  const old = new Map(fieldsOf(before).map((field) => [field.key, field.value]));
  const changed = fieldsOf(after)
    .filter((field) => field.key !== "title" && isPlain(field.value) && (old.get(field.key) ?? "") !== (field.value ?? ""))
    .map((field) => ({ label: field.label ?? field.key, from: plain(old.get(field.key)), to: plain(field.value) }));
  return (before?.title ?? "") === (after?.title ?? "")
    ? changed
    : [{ label: "Title", from: before?.title ?? "", to: after?.title ?? "" }, ...changed];
}

function contentsOf(value: unknown): GadgetContents | undefined {
  return typeof value === "object" && value !== null ? (value as GadgetContents) : undefined;
}

function fieldsOf(contents: GadgetContents | undefined): GadgetField[] {
  return (contents?.properties?.gadget?.propertyPages ?? []).flatMap((page) => page.properties ?? []);
}

function isPlain(value: unknown): boolean {
  return value === null || value === undefined || typeof value !== "object";
}

function plain(value: unknown): string {
  return isPlain(value) ? String(value ?? "") : "";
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
