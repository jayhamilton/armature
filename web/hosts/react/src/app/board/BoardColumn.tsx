import { useLayoutEffect, useRef } from 'react';
import { useDroppable } from '@dnd-kit/core';
import { animationService } from '../animation/animation.service';
import { DraggableGadget } from './DraggableGadget';
import type { GadgetDrag } from './gadget-drag';
import type { IGadget } from '../gadgets/common/gadget-common/gadget-base/gadget.model';

/**
 * One column of stacked gadgets, and a place to drop one. While a gadget is dragged over it, the column is marked
 * and an empty slot shows where the gadget lands. The dragged gadget itself stays in the column it came from, out
 * of sight, until it is dropped: moving it on every step would start it again each time.
 */
export function BoardColumn({
  id,
  rowIndex,
  columnIndex,
  span,
  gadgets,
  drag,
  disabled,
}: {
  id: string;
  rowIndex: number;
  columnIndex: number;
  /** How many of the board's twelve grid columns it takes. */
  span: number;
  gadgets: IGadget[];
  drag: GadgetDrag | null;
  disabled: boolean;
}) {
  const { setNodeRef } = useDroppable({ id, disabled, data: { rowIndex, columnIndex } });
  const column = useRef<HTMLDivElement | null>(null);
  const isTarget = drag?.slot.rowIndex === rowIndex && drag.slot.columnIndex === columnIndex;
  const dragged = drag ? gadgets.findIndex((gadget) => gadget.instanceId === drag.instanceId) : -1;
  // Moved with the keyboard, the gadget is still in sight where it was, so there it needs no slot.
  const showSlot = isTarget && !(drag.by === 'keyboard' && dragged === drag.slot.index);
  useGlide(column, isTarget ? drag.slot.index : -1, drag !== null);

  const items = gadgets.map((gadget) => (
    <DraggableGadget
      key={gadget.instanceId}
      gadget={gadget}
      disabled={disabled}
      draggedFrom={drag?.by === 'pointer' && drag.instanceId === gadget.instanceId ? drag.box : undefined}
      moving={drag?.by === 'keyboard' && drag.instanceId === gadget.instanceId}
    />
  ));
  if (showSlot) {
    // The slot's index does not count the dragged gadget, which is still among the items.
    const at = dragged !== -1 && dragged < drag.slot.index ? drag.slot.index + 1 : drag.slot.index;
    items.splice(
      at,
      0,
      <div key="slot" className="gadget-drop-slot" data-testid="gadget-drop-slot" style={{ height: drag.box.height }} />
    );
  }

  return (
    <div
      ref={(element) => {
        column.current = element;
        setNodeRef(element);
      }}
      style={{ gridColumn: `span ${span}` }}
      data-drop-target={isTarget ? 'true' : undefined}
      className={['gadget-column', drag ? 'column-accepts-drop' : '', gadgets.length === 0 ? 'empty-column-placeholder' : '']
        .filter(Boolean)
        .join(' ')}
    >
      {items}
    </div>
  );
}

/** Gadgets glide to their new place when the slot opens, moves, or closes, instead of jumping. */
function useGlide(column: React.RefObject<HTMLDivElement | null>, slot: number, dragging: boolean): void {
  const tops = useRef(new Map<string, number>());
  useLayoutEffect(() => {
    const before = tops.current;
    tops.current = new Map();
    for (const gadget of column.current?.querySelectorAll<HTMLElement>(':scope > [data-gadget]') ?? []) {
      const key = gadget.dataset.gadget!;
      const top = gadget.offsetTop;
      tops.current.set(key, top);
      const moved = (before.get(key) ?? top) - top;
      if (dragging && moved !== 0 && !animationService.prefersReducedMotion) {
        gadget.animate([{ transform: `translateY(${moved}px)` }, { transform: 'none' }], { duration: 200, easing: 'ease-out' });
      }
    }
  }, [column, slot, dragging]);
}
