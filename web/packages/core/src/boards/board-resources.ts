/**
 * The board resources as the backend sends them (`BoardRepresentations`, INC-01a to INC-01c3). Plain
 * data: the local copy keeps exactly what the server sends, so nothing is lost on the way back.
 */

/** A reference to another resource: TMF 630's `id` and `href`, with its `@type`. */
export interface Ref {
  readonly id: string;
  readonly href?: string;
  readonly "@type"?: string;
}

export interface ColumnResource {
  readonly gadgetInstance: readonly Ref[];
}

export interface RowResource {
  readonly id: string;
  readonly href: string;
  readonly "@type": "BoardRow";
  readonly structure: string;
  readonly columns: readonly ColumnResource[];
}

export interface BoardResource {
  readonly id: string;
  readonly href: string;
  readonly "@type": "Board";
  readonly title: string;
  readonly description?: string;
  readonly icon?: string;
  readonly contentWidth?: string;
  readonly state: string;
  readonly owner?: Ref;
  readonly organization?: Ref;
  readonly version: number;
  readonly creationDate?: string;
  readonly lastUpdate?: string;
  readonly rows: readonly RowResource[];
}

export interface GadgetInstanceResource {
  readonly id: string;
  readonly href: string;
  /** The gadget's own type, such as `BarChartGadget`. */
  readonly "@type": string;
  readonly "@baseType": "GadgetInstance";
  readonly title?: string;
  readonly board: Ref;
  readonly row: Ref;
  readonly column: number;
  readonly order: number;
  readonly properties?: Readonly<Record<string, unknown>>;
}

/** The board details a person can change (the backend's `BOARD_EDITABLE`). */
export interface BoardDetails {
  readonly title?: string;
  readonly description?: string;
  readonly icon?: string;
  readonly contentWidth?: string;
}

/** How many columns each row layout has (the backend's `RowLayout`). */
export const ROW_LAYOUT_COLUMNS: Readonly<Record<string, number>> = {
  one_col: 1,
  one_col_full: 1,
  two_col_equal: 2,
  two_col_narrow_wide: 2,
  two_col_wide_narrow: 2,
  three_col_equal: 3,
  masonry: 4,
};

export function boardHref(id: string): string {
  return `/board/${id}`;
}

export function rowHref(boardId: string, rowId: string): string {
  return `${boardHref(boardId)}/row/${rowId}`;
}

export function gadgetHref(id: string): string {
  return `/gadgetInstance/${id}`;
}
