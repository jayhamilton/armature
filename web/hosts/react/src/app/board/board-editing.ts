import { HostBoardEditing, type HostEditingView, type Transition } from '@armature/core';
import { BehaviorSubject } from 'rxjs';
import { eventService } from '../eventservice/event.service';
import { syncController } from './sync-controller';
import { boardRepository } from './synced-board.repository';

export type { HostEditingView, Transition };

/**
 * Core's `HostBoardEditing` for the React host (INC-02c2): what the board on screen offers, from its
 * links, as an observable. It reads the links again whenever boards change elsewhere or the server
 * answers, and stops waiting for an answer when the sync stops on a refused change.
 */
const editing = new HostBoardEditing(boardRepository.boards);
const view = new BehaviorSubject<HostEditingView>(editing.view());
editing.subscribe((next) => view.next(next));

eventService.listenForBoardsChangedElsewhereEvent().subscribe(() => void editing.refresh());
syncController.view$.subscribe((sync) => {
  if (sync.kind === 'conflict' || sync.kind === 'error') editing.failed();
});

export const boardEditing = Object.assign(editing, { view$: view.asObservable(), current: () => view.value });
