import type { CollisionDetection } from '@dnd-kit/core';
import type { IBoard } from './board.model';

/** A place on the board: before the gadget at `index`, counted without the gadget being dragged. */
export interface DropSlot {
  rowIndex: number;
  columnIndex: number;
  index: number;
}

/** The gadget being dragged, the room it takes up, and where it would land now. */
export interface GadgetDrag {
  instanceId: number;
  box: { top: number; left: number; width: number; height: number };
  slot: DropSlot;
}

export const gadgetDragId = (instanceId: number) => `gadget-${instanceId}`;

export const instanceIdOf = (dragId: string | number) => Number(String(dragId).replace('gadget-', ''));

/** A gadget's slot on the board, found by the id its element carries. */
export const gadgetElement = (instanceId: number) => document.querySelector<HTMLElement>(`[data-gadget="${gadgetDragId(instanceId)}"]`);

export const sameSlot = (a: DropSlot, b: DropSlot) =>
  a.rowIndex === b.rowIndex && a.columnIndex === b.columnIndex && a.index === b.index;

/** How far into a gadget the pointer goes before the slot changes sides, at most; half of a small gadget. */
const REACH = 60;

/**
 * The column under the pointer, and the place in it. The slot passes a gadget soon after the pointer enters it, from
 * either side. The way back is never shorter than the room the slot took on the other side, or a gadget taller than
 * the slot would send it back and forth. It reads offsets, not rectangles, so gadgets still gliding to a new place
 * are judged by where they will be.
 */
export const slotUnderPointer: CollisionDetection = ({ active, droppableContainers, pointerCoordinates }) => {
  if (!pointerCoordinates) return [];
  const { x, y } = pointerCoordinates;
  for (const droppableContainer of droppableContainers) {
    const column = droppableContainer.node.current;
    if (!column) continue;
    const rect = column.getBoundingClientRect();
    if (x < rect.left || x > rect.right || y < rect.top || y > rect.bottom) continue;

    const slot = column.querySelector<HTMLElement>(':scope > .gadget-drop-slot');
    const slotTop = slot?.offsetTop ?? Infinity;
    const slotHeight = slot?.offsetHeight ?? active.rect.current.initial?.height ?? 0;
    const passed = ({ offsetTop, offsetHeight }: HTMLElement) => {
      const reach = Math.min(offsetHeight / 2, REACH);
      const edge = offsetTop < slotTop ? Math.min(offsetHeight - reach, slotHeight + reach) : reach;
      return y - rect.top > offsetTop + edge;
    };
    const others = [...column.querySelectorAll<HTMLElement>(':scope > [data-gadget]')].filter(
      (gadget) => gadget.dataset.gadget !== active.id
    );
    const index = others.filter(passed).length;
    return [{ id: droppableContainer.id, data: { droppableContainer, slot: { ...droppableContainer.data.current, index } } }];
  }
  return [];
};

export function findGadgetLocation(board: IBoard, instanceId: number) {
  for (let rowIndex = 0; rowIndex < board.rows.length; rowIndex++) {
    const columns = board.rows[rowIndex].columns;
    for (let columnIndex = 0; columnIndex < columns.length; columnIndex++) {
      const gadgetIndex = columns[columnIndex].gadgets.findIndex((g) => g.instanceId === instanceId);
      if (gadgetIndex !== -1) return { rowIndex, columnIndex, gadgetIndex };
    }
  }
  return undefined;
}

/** Moves the gadget into the slot; false when it is there already, or the board no longer has one of the two. */
export function moveToSlot(board: IBoard, instanceId: number, slot: DropSlot): boolean {
  const from = findGadgetLocation(board, instanceId);
  const target = board.rows[slot.rowIndex]?.columns[slot.columnIndex];
  if (!from || !target) return false;
  if (sameSlot(slot, { rowIndex: from.rowIndex, columnIndex: from.columnIndex, index: from.gadgetIndex })) return false;
  const [gadget] = board.rows[from.rowIndex].columns[from.columnIndex].gadgets.splice(from.gadgetIndex, 1);
  target.gadgets.splice(slot.index, 0, gadget);
  return true;
}
