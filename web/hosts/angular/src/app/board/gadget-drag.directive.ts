import { DestroyRef, Directive, inject } from '@angular/core';
import { CdkDrag, CdkDropList } from '@angular/cdk/drag-drop';
import { stillGadget } from '@armature/elements';
import { GadgetMoveService } from './gadget-move.service';

/**
 * What the board shows while a gadget is dragged (INC-12a), on top of the CDK's own drag. The CDK copies the card
 * twice, for the ghost and for the slot it leaves. A plain copy of a chart draws sample data and a copy of an app
 * runs it again, so the ghost gets a still picture and the slot is emptied. The picture is taken as the pointer goes
 * down: once the drag starts, the CDK has moved the card, and a moved chart is blank until it draws again. The column
 * the gadget would land in is marked for the styles.
 */
@Directive({ selector: 'mat-card[cdkDrag]' })
export class GadgetDragDirective {
  private readonly drag = inject<CdkDrag>(CdkDrag, { self: true });
  private readonly gadgetMove = inject(GadgetMoveService);
  private start = { x: 0, y: 0 };
  private still: HTMLElement | undefined;
  private height = 0;
  private target: HTMLElement | undefined;

  constructor() {
    this.drag._dragRef.beforeStarted.subscribe(() => {
      this.gadgetMove.takeDragCancelled();
      const card = this.drag.getRootElement();
      this.still = card.cloneNode(true) as HTMLElement;
      stillGadget(card, this.still);
      this.height = card.offsetHeight;
    });
    this.drag.started.subscribe(({ event }) => {
      if (event instanceof MouseEvent) this.start = { x: event.clientX, y: event.clientY };
      document.addEventListener('keydown', this.onKeyDown, true);
      const ghost = document.querySelector<HTMLElement>('mat-card.cdk-drag-preview');
      if (ghost && this.still) {
        ghost.replaceChildren(...this.still.childNodes);
        ghost.inert = true;
        ghost.dataset['testid'] = 'gadget-ghost';
      }
      const slot = this.drag.getPlaceholderElement();
      slot.replaceChildren();
      slot.style.height = `${this.height}px`;
      slot.dataset['testid'] = 'gadget-drop-slot';
      // Before the CDK measures the columns, which it does next: the styles close gaps while this is set.
      document.body.classList.add('dragging-gadget');
      this.mark(this.drag.dropContainer);
    });
    this.drag.entered.subscribe(({ container }) => this.mark(container));
    this.drag.ended.subscribe(() => this.clear());
    inject(DestroyRef).onDestroy(() => this.clear());
  }

  /**
   * Escape cancels the drag (INC-12b). The CDK can only drop, so the ghost is sent back to where it was picked up and
   * let go there, and the board is told to change nothing.
   */
  private readonly onKeyDown = (event: KeyboardEvent): void => {
    if (event.key !== 'Escape') return;
    event.preventDefault();
    event.stopPropagation();
    this.gadgetMove.cancelDrag();
    const at = { bubbles: true, clientX: this.start.x, clientY: this.start.y };
    document.dispatchEvent(new MouseEvent('mousemove', at));
    document.dispatchEvent(new MouseEvent('mouseup', at));
  };

  private mark(column: CdkDropList): void {
    this.target?.removeAttribute('data-drop-target');
    this.target = column.element.nativeElement;
    this.target.setAttribute('data-drop-target', 'true');
  }

  private clear(): void {
    document.removeEventListener('keydown', this.onKeyDown, true);
    if (!this.target) return;
    this.target.removeAttribute('data-drop-target');
    this.target = undefined;
    document.body.classList.remove('dragging-gadget');
  }
}
