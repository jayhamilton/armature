/**
 * The board's grid (INC-12c). Every row of a board has the same twelve columns, and a layout says how many of them
 * each of the row's own columns spans. So the edges of one row line up with those of the next, whatever their layouts.
 */
export const BOARD_GRID_COLUMNS = 12;

export interface RowLayout {
  /** The name a row stores as its `structure` (the backend's `RowLayout`). */
  readonly structure: string;
  readonly label: string;
  /** How many of the board's twelve columns each column takes. */
  readonly spans: readonly number[];
}

/** The layouts a person chooses from, in the order they are offered. A new one is a new entry. */
export const ROW_LAYOUTS: readonly RowLayout[] = [
  { structure: "one_col", label: "One column", spans: [12] },
  { structure: "two_col_equal", label: "Two equal columns", spans: [6, 6] },
  { structure: "two_col_narrow_wide", label: "One third, then two thirds", spans: [4, 8] },
  { structure: "two_col_wide_narrow", label: "Two thirds, then one third", spans: [8, 4] },
  { structure: "three_col_equal", label: "Three equal columns", spans: [4, 4, 4] },
  { structure: "masonry", label: "Four equal columns", spans: [3, 3, 3, 3] },
];

/** Names older boards and the backend still use for a layout that is now the same as another. */
const SAME_AS: Readonly<Record<string, string>> = { one_col_full: "one_col" };

/** The layout a stored name stands for; undefined when it is not known here. */
export function rowLayoutOf(structure: string): RowLayout | undefined {
  const name = SAME_AS[structure] ?? structure;
  return ROW_LAYOUTS.find((layout) => layout.structure === name);
}

/** How many columns each stored layout name has. */
export const ROW_LAYOUT_COLUMNS: Readonly<Record<string, number>> = Object.fromEntries(
  [...ROW_LAYOUTS.map((layout) => layout.structure), ...Object.keys(SAME_AS)].map((name) => [name, rowLayoutOf(name)!.spans.length])
);

/** The spans of a row's columns. A row whose columns do not match its layout shares the grid out evenly. */
export function columnSpans(structure: string, columnCount: number): readonly number[] {
  const spans = rowLayoutOf(structure)?.spans;
  if (spans?.length === columnCount) return spans;
  return Array.from({ length: columnCount }, () => Math.max(1, Math.floor(BOARD_GRID_COLUMNS / columnCount)));
}
