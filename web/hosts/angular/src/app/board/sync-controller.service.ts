import { Injectable, signal } from '@angular/core';
import { HostSync, type SyncView } from '@armature/core';
import { EventService } from '../eventservice/event.service';
import { SyncedBoardRepository } from './synced-board.repository';

/**
 * Core's `HostSync` for the Angular host (INC-01d4b): it reaches the backend through `ng serve`'s
 * proxy, signs in by leaving for the backend, and redraws the boards through the event service when
 * changes arrive from elsewhere. `view` is a signal, so the indicator redraws by itself.
 */
@Injectable({ providedIn: 'root' })
export class SyncController {
  readonly view = signal<SyncView>({ kind: 'standalone' });
  readonly sync: HostSync;

  constructor(repository: SyncedBoardRepository, eventService: EventService) {
    this.sync = new HostSync(
      repository.boards,
      { events: window, cookies: () => document.cookie, navigate: (url) => window.location.assign(url) },
      () => eventService.emitBoardsChangedElsewhereEvent()
    );
    this.sync.subscribe((view) => this.view.set(view));
  }
}
