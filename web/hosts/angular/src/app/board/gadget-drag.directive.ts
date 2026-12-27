import { DestroyRef, Directive, inject } from '@angular/core';
import { CdkDrag, CdkDropList } from '@angular/cdk/drag-drop';
import { stillGadget } from '@armature/elements';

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
  private still: HTMLElement | undefined;
  private height = 0;
  private target: HTMLElement | undefined;

  constructor() {
    this.drag._dragRef.beforeStarted.subscribe(() => {
      const card = this.drag.getRootElement();
      this.still = card.cloneNode(true) as HTMLElement;
      stillGadget(card, this.still);
      this.height = card.offsetHeight;
    });
    this.drag.started.subscribe(() => {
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

  private mark(column: CdkDropList): void {
    this.target?.removeAttribute('data-drop-target');
    this.target = column.element.nativeElement;
    this.target.setAttribute('data-drop-target', 'true');
  }

  private clear(): void {
    if (!this.target) return;
    this.target.removeAttribute('data-drop-target');
    this.target = undefined;
    document.body.classList.remove('dragging-gadget');
  }
}
