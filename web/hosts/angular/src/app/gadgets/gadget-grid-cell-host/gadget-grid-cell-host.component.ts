import {
  Component,
  ViewContainerRef,
  input,
  effect,
  Type,
  ChangeDetectionStrategy
} from '@angular/core';
import { IGadget } from '../common/gadget-common/gadget-base/gadget.model';
import { GadgetBase } from '../common/gadget-common/gadget-base/gadget.base';
import { AnimationService } from '../../animation/animation.service';
import { SyncController } from '../../board/sync-controller.service';
import { GADGET_REGISTRY } from '../gadget-registry';

@Component({
    selector: 'gadget-grid-cell-host',
    template: '',
    // The gadget is this element's sibling; shown, the empty element adds a gap above each one.
    styles: ':host { display: none; }',
    changeDetection: ChangeDetectionStrategy.Eager
})
export class GadgetGridCellHostComponent {
  gadgetData = input.required<IGadget>();

  // Bumped on every gadgetData change so a dynamic import for a superseded
  // value can't create a component after a newer one already has.
  private loadToken = 0;

  /** The gadget on screen and what it was drawn from. */
  private drawn: { readonly gadget: GadgetBase; readonly data: IGadget; readonly signedIn: boolean } | undefined;

  constructor(
    private componentHost: ViewContainerRef,
    private animationService: AnimationService,
    private syncController: SyncController
  ) {
    effect(() => {
      const data = this.gadgetData();
      if (!this.keepGadget(data)) this.loadGadget(data);
    });
  }

  /**
   * Keeps the gadget on screen when a refresh of the board brings it nothing
   * new, or something it can take while running. A gadget starts following
   * its data when it is built, and only with a session, so one built before
   * the session began is built again.
   */
  private keepGadget(data: IGadget): boolean {
    const drawn = this.drawn;
    if (!drawn || drawn.data.componentType !== data.componentType || drawn.data.instanceId !== data.instanceId) return false;
    if (drawn.signedIn !== this.syncController.sync.signedIn) return false;
    if (JSON.stringify(drawn.data) === JSON.stringify(data)) return true;
    if (!drawn.gadget.updateConfiguration(data)) return false;
    this.drawn = { ...drawn, data };
    return true;
  }

  private async loadGadget(data: IGadget) {
    const token = ++this.loadToken;
    const loader = GADGET_REGISTRY[data.componentType];
    this.componentHost.clear();
    this.drawn = undefined;
    if (!loader) return;

    const componentType: Type<GadgetBase> = await loader();
    if (token !== this.loadToken) return;

    const gadgetRef = this.componentHost.createComponent(componentType);
    gadgetRef.instance.initializeConfiguration(data);
    this.drawn = { gadget: gadgetRef.instance, data, signedIn: this.syncController.sync.signedIn };

    // createComponent inserts the gadget as a sibling of this host element,
    // so the gadget's own root is what needs animating, not the host.
    const element: HTMLElement = gadgetRef.location.nativeElement;

    // Layout changes rebuild these components rather than moving them, so
    // stamp a stable id Flip can use to match the new element back to where
    // the old one was.
    element.setAttribute(AnimationService.FLIP_ID_ATTR, String(data.instanceId));

    this.animationService.gadgetEnter(element);
  }
}
