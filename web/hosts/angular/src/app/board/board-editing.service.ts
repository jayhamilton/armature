import { Injectable } from '@angular/core';
import { HostBoardEditing, type HostEditingView, type Transition } from '@armature/core';
import { BehaviorSubject, Observable } from 'rxjs';
import { EventService } from '../eventservice/event.service';
import { RedrawService } from '../redraw/redraw.service';
import { SyncController } from './sync-controller.service';
import { SyncedBoardRepository } from './synced-board.repository';

export type { HostEditingView, Transition };

/**
 * Core's `HostBoardEditing` for the Angular host (INC-02c2): what the board on screen offers, from its
 * links. It reads them again whenever boards change elsewhere or the server answers, stops waiting
 * for an answer when the sync stops on a refused change, and redraws the zoneless app after each
 * change, as the repository does.
 */
@Injectable({ providedIn: 'root' })
export class BoardEditingService {
  private readonly editing: HostBoardEditing;
  private readonly subject: BehaviorSubject<HostEditingView>;
  readonly view$: Observable<HostEditingView>;

  constructor(repository: SyncedBoardRepository, eventService: EventService, sync: SyncController, redraw: RedrawService) {
    this.editing = new HostBoardEditing(repository.boards);
    this.subject = new BehaviorSubject(this.editing.view());
    this.view$ = this.subject.asObservable();
    this.editing.subscribe((view) => {
      this.subject.next(view);
      redraw.redraw();
    });
    eventService.listenForBoardsChangedElsewhereEvent().subscribe(() => void this.editing.refresh());
    sync.sync.subscribe((view) => {
      if (view.kind === 'conflict' || view.kind === 'error') this.editing.failed();
    });
  }

  current(): HostEditingView {
    return this.subject.value;
  }

  show(boardId: number): Promise<void> {
    return this.editing.show(boardId);
  }

  togglePause(): void {
    this.editing.togglePause();
  }

  /** A refused transition shows in the sync status; the board keeps the links it had. */
  fire(transition: Transition): void {
    this.editing.fire(transition).catch(() => undefined);
  }
}
