import { Injectable, signal } from '@angular/core';
import { describeSlot, moveDirectionOf, sameSlot, slotOf, stepSlot, type GadgetSlot, type MovableRow } from '@armature/core';
import { AnimationService } from '../animation/animation.service';

/** The gadget being moved with the keyboard, the room it takes up, and where it would land now. */
export interface MovingGadget {
  readonly instanceId: number;
  readonly slot: GadgetSlot;
  readonly height: number;
}

/** What the board lends the service: its rows, and how to move a gadget on it. */
export interface MovableBoard {
  rows(): readonly MovableRow[];
  /** Moves the gadget and saves the board; false when it did not move. */
  move(instanceId: number, slot: GadgetSlot): boolean;
}

/**
 * Moving gadgets with the keyboard (INC-12b): each gadget's header has the button, the board shows the slot and
 * moves the gadget. Also remembers that a drag with the pointer was cancelled, which the CDK has no way to say.
 */
@Injectable({ providedIn: 'root' })
export class GadgetMoveService {
  readonly moving = signal<MovingGadget | undefined>(undefined);
  /** What a screen reader says about the move. */
  readonly message = signal('');
  private board: MovableBoard | undefined;
  private dragCancelled = false;

  connect(board: MovableBoard): void {
    this.board = board;
  }

  /** Picks the gadget up, or drops the one picked up. */
  toggle(instanceId: number, title: string): void {
    if (!this.board) return;
    const rows = this.board.rows();
    const moving = this.moving();
    if (moving) {
      const place = describeSlot(rows, moving.instanceId, moving.slot);
      this.stop(moving);
      const moved = this.board.move(moving.instanceId, moving.slot);
      this.message.set(moved ? `Dropped in ${place}.` : 'Dropped where it was.');
      if (moved) this.focusMoveButton(moving.instanceId);
      return;
    }
    const slot = slotOf(rows, instanceId);
    const element = this.elementOf(instanceId);
    if (!slot || !element) return;
    element.setAttribute('data-moving', 'true');
    this.moving.set({ instanceId, slot, height: element.querySelector<HTMLElement>('mat-card')?.offsetHeight ?? 0 });
    this.message.set(`Picked up ${title}, in ${describeSlot(rows, instanceId, slot)}.`);
  }

  onKeyDown(event: KeyboardEvent): void {
    const moving = this.moving();
    if (!moving || !this.board) return;
    if (event.key === 'Escape') {
      event.preventDefault();
      this.cancel();
      return;
    }
    const direction = moveDirectionOf(event.key);
    if (!direction) return;
    event.preventDefault();
    const slot = stepSlot(this.board.rows(), moving.instanceId, moving.slot, direction);
    if (sameSlot(slot, moving.slot)) return;
    this.moving.set({ ...moving, slot });
    this.message.set(`Now ${describeSlot(this.board.rows(), moving.instanceId, slot)}.`);
  }

  cancel(): void {
    const moving = this.moving();
    if (!moving) return;
    this.stop(moving);
    this.message.set('Move cancelled.');
  }

  /** The drag now ending was cancelled with Escape: the board leaves everything where it was. */
  cancelDrag(): void {
    this.dragCancelled = true;
  }

  /** Whether the drag that just ended was cancelled; asking forgets it. */
  takeDragCancelled(): boolean {
    const cancelled = this.dragCancelled;
    this.dragCancelled = false;
    return cancelled;
  }

  private stop(moving: MovingGadget): void {
    this.moving.set(undefined);
    this.elementOf(moving.instanceId)?.removeAttribute('data-moving');
  }

  private elementOf(instanceId: number): HTMLElement | null {
    return document.querySelector(`[${AnimationService.FLIP_ID_ATTR}="${instanceId}"]`);
  }

  /** In another column the gadget is built again, and is there a moment later. */
  private focusMoveButton(instanceId: number, until = Date.now() + 2000): void {
    requestAnimationFrame(() => {
      const button = this.elementOf(instanceId)?.querySelector<HTMLElement>('.gadget-handle');
      if (button) button.focus();
      else if (Date.now() < until) this.focusMoveButton(instanceId, until);
    });
  }
}
