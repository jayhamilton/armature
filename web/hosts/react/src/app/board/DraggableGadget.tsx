import { useDraggable } from '@dnd-kit/core';
import { DragHandleContext } from './DragHandleContext';
import { gadgetDragId, type GadgetDrag } from './gadget-drag';
import { GadgetHost } from '../gadgets/gadget-grid-cell-host/GadgetHost';
import type { IGadget } from '../gadgets/common/gadget-common/gadget-base/gadget.model';

/**
 * One draggable gadget in a board column. While it is dragged, its ghost follows the pointer and it waits, unseen,
 * where it was: `draggedFrom` keeps its size, so a chart does not redraw and an app's frame does not load again.
 * The drag handle itself is exposed to GadgetHeader via DragHandleContext (see that file for why) instead of
 * making the whole card draggable.
 */
export function DraggableGadget({
  gadget,
  disabled,
  draggedFrom,
  moving,
}: {
  gadget: IGadget;
  disabled: boolean;
  draggedFrom?: GadgetDrag['box'];
  /** Picked up with the keyboard. */
  moving: boolean;
}) {
  const id = gadgetDragId(gadget.instanceId);
  const { listeners, setNodeRef, setActivatorNodeRef } = useDraggable({ id, disabled });

  return (
    <div
      ref={setNodeRef}
      data-gadget={id}
      data-moving={moving || undefined}
      style={draggedFrom && { ...draggedFrom, position: 'absolute', visibility: 'hidden', pointerEvents: 'none' }}
    >
      <DragHandleContext.Provider value={disabled ? null : { listeners, setActivatorNodeRef }}>
        <GadgetHost gadgetData={gadget} />
      </DragHandleContext.Provider>
    </div>
  );
}
