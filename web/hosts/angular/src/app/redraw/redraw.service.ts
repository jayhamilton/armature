import { ApplicationRef, inject, Injectable } from '@angular/core';

/**
 * Asks for a redraw of the whole screen, for a change made outside any event Angular sees: an answer
 * from IndexedDB or the server, or a subscription to the event service.
 *
 * `ApplicationRef.tick()` is not enough. In a zoneless app it checks only the views already marked as
 * changed, so with none marked it draws nothing, and the change appears only when something else, such
 * as a mouse move, marks one (INC-11g). Marking the root view makes Angular's own scheduler draw it
 * and every `Eager` view below it, once, however many changes ask before then.
 */
@Injectable({ providedIn: 'root' })
export class RedrawService {
  private readonly appRef = inject(ApplicationRef);

  redraw(): void {
    if (this.appRef.destroyed) return;
    for (const root of this.appRef.components) root.changeDetectorRef.markForCheck();
  }
}
