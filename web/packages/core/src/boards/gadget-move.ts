/**
 * Where a gadget can go on a board, shared by the hosts (INC-12b): the pointer and the keyboard both choose a slot, and
 * the gadget is moved into it once, when it is dropped.
 */

/** A place on the board: before the gadget at `index`, counted without the gadget being moved. */
export interface GadgetSlot {
  readonly rowIndex: number;
  readonly columnIndex: number;
  readonly index: number;
}

/** What moving needs of a host's board. */
export interface MovableRow {
  columns: { gadgets: { instanceId: number }[] }[];
}

export type MoveDirection = "up" | "down" | "left" | "right";

/** Read out with a gadget's move button. */
export const MOVE_INSTRUCTIONS =
  "Press space or enter to pick up the gadget. Then use the arrow keys to choose a place, space or enter to drop it there, and escape to cancel.";

export function sameSlot(a: GadgetSlot, b: GadgetSlot): boolean {
  return a.rowIndex === b.rowIndex && a.columnIndex === b.columnIndex && a.index === b.index;
}

/** The slot the gadget is in now. */
export function slotOf(rows: readonly MovableRow[], instanceId: number): GadgetSlot | undefined {
  for (const [rowIndex, row] of rows.entries()) {
    for (const [columnIndex, column] of row.columns.entries()) {
      const index = column.gadgets.findIndex((gadget) => gadget.instanceId === instanceId);
      if (index !== -1) return { rowIndex, columnIndex, index };
    }
  }
  return undefined;
}

/**
 * The next slot in a direction, or the same one at the edge of the board. Up and down go through the column and on into
 * the row above or below; left and right go to the next column of the row, at the same height when it is that long.
 */
export function stepSlot(rows: readonly MovableRow[], instanceId: number, slot: GadgetSlot, direction: MoveDirection): GadgetSlot {
  const places = (rowIndex: number, columnIndex: number) => othersIn(rows, instanceId, rowIndex, columnIndex);
  const { rowIndex, columnIndex, index } = slot;
  if (direction === "left" || direction === "right") {
    const next = columnIndex + (direction === "left" ? -1 : 1);
    if (!rows[rowIndex]?.columns[next]) return slot;
    return { rowIndex, columnIndex: next, index: Math.min(index, places(rowIndex, next)) };
  }
  if (direction === "up" && index > 0) return { ...slot, index: index - 1 };
  if (direction === "down" && index < places(rowIndex, columnIndex)) return { ...slot, index: index + 1 };
  const nextRow = rowIndex + (direction === "up" ? -1 : 1);
  const columns = rows[nextRow]?.columns.length ?? 0;
  if (columns === 0) return slot;
  const column = Math.min(columnIndex, columns - 1);
  return { rowIndex: nextRow, columnIndex: column, index: direction === "up" ? places(nextRow, column) : 0 };
}

/** Moves the gadget into the slot; false when it is there already, or the board no longer has one of the two. */
export function moveToSlot(rows: readonly MovableRow[], instanceId: number, slot: GadgetSlot): boolean {
  const from = slotOf(rows, instanceId);
  const target = rows[slot.rowIndex]?.columns[slot.columnIndex];
  if (!from || !target || sameSlot(from, slot)) return false;
  const [gadget] = rows[from.rowIndex]!.columns[from.columnIndex]!.gadgets.splice(from.index, 1);
  target.gadgets.splice(slot.index, 0, gadget!);
  return true;
}

/** The slot in words, for a screen reader. */
export function describeSlot(rows: readonly MovableRow[], instanceId: number, slot: GadgetSlot): string {
  const total = othersIn(rows, instanceId, slot.rowIndex, slot.columnIndex) + 1;
  return `row ${slot.rowIndex + 1}, column ${slot.columnIndex + 1}, place ${slot.index + 1} of ${total}`;
}

/** The direction an arrow key stands for. */
export function moveDirectionOf(key: string): MoveDirection | undefined {
  return key.startsWith("Arrow") ? (key.slice(5).toLowerCase() as MoveDirection) : undefined;
}

function othersIn(rows: readonly MovableRow[], instanceId: number, rowIndex: number, columnIndex: number): number {
  return (rows[rowIndex]?.columns[columnIndex]?.gadgets ?? []).filter((gadget) => gadget.instanceId !== instanceId).length;
}
