/** What comparing two readings needs of a host's gadget. */
export interface ComparableGadget {
  instanceId: number;
  componentType?: string;
  title?: string;
  subtitle?: string;
  propertyPages?: unknown;
}

/** What comparing two readings needs of a host's board. */
export interface ComparableBoard {
  id: number;
  rows: { columns: { gadgets: ComparableGadget[] }[] }[];
}

/** How the board on screen differs from a newer reading of it. */
export interface WhatChanged {
  /** The gadgets that are new or say something else, in the board's order. */
  readonly gadgets: readonly number[];
  /** Whether gadgets came, went, or stand somewhere else. */
  readonly places: boolean;
}

/**
 * What the assistant, or someone else, changed on the board on screen (INC-16d), so that a host can show it. Nothing
 * when it is another board.
 */
export function whatChanged(before: ComparableBoard | null | undefined, after: ComparableBoard | null | undefined): WhatChanged {
  if (!before || !after || before.id !== after.id) return { gadgets: [], places: false };
  const said = new Map(gadgetsOf(before).map((gadget) => [gadget.instanceId, says(gadget)]));
  return {
    gadgets: gadgetsOf(after).filter((gadget) => said.get(gadget.instanceId) !== says(gadget)).map((gadget) => gadget.instanceId),
    places: placesOf(before) !== placesOf(after),
  };
}

const gadgetsOf = (board: ComparableBoard) => (board.rows ?? []).flatMap((row) => row.columns.flatMap((column) => column.gadgets));

const placesOf = (board: ComparableBoard) =>
  JSON.stringify((board.rows ?? []).map((row) => row.columns.map((column) => column.gadgets.map((gadget) => gadget.instanceId))));

const says = ({ componentType, title, subtitle, propertyPages }: ComparableGadget) => JSON.stringify([componentType, title, subtitle, propertyPages]);
