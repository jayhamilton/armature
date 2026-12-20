import { HostSync, type SyncView } from '@armature/core';
import { BehaviorSubject } from 'rxjs';
import { eventService } from '../eventservice/event.service';
import { boardRepository } from './synced-board.repository';

export type { SyncView };

/**
 * Core's `HostSync` for the React host (INC-01d3, shared since INC-01d4a): it reaches the backend
 * through the dev server's proxy, signs in by leaving for the backend, and redraws the boards through
 * the event service when changes arrive from elsewhere.
 */
const hostSync = new HostSync(
  boardRepository.boards,
  { events: window, cookies: () => document.cookie, navigate: (url) => window.location.assign(url) },
  () => eventService.emitBoardsChangedElsewhereEvent()
);

const view = new BehaviorSubject<SyncView>({ kind: 'standalone' });
hostSync.subscribe((next) => view.next(next));

export const syncController = Object.assign(hostSync, { view$: view.asObservable() });
