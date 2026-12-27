import type { CollisionDetection } from '@dnd-kit/core';
import type { GadgetSlot } from '@armature/core';

/** The gadget being moved, the room it takes up, and where it would land now. */
export interface GadgetDrag {
  instanceId: number;
  box: { top: number; left: number; width: number; height: number };
  slot: GadgetSlot;
  /** Moved with the keyboard, the gadget stays in sight, so its move button keeps the focus. */
  by: 'pointer' | 'keyboard';
}

export const gadgetDragId = (instanceId: number) => `gadget-${instanceId}`;

export const instanceIdOf = (dragId: string | number) => Number(String(dragId).replace('gadget-', ''));

/** A gadget's slot on the board, found by the id its element carries. */
export const gadgetElement = (instanceId: number) => document.querySelector<HTMLElement>(`[data-gadget="${gadgetDragId(instanceId)}"]`);

/** Gives a moved gadget's move button the focus again: in another column the gadget is a new one, loaded a moment later. */
export function focusMoveButton(instanceId: number, until = Date.now() + 2000): void {
  requestAnimationFrame(() => {
    const button = gadgetElement(instanceId)?.querySelector<HTMLElement>('.gadget-handle');
    if (button) button.focus();
    else if (Date.now() < until) focusMoveButton(instanceId, until);
  });
}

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
