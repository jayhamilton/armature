import { ApplicationRef, Injectable } from '@angular/core';
import { HostBoardRepository, IndexedDbBoardStore } from '@armature/core';
import { Observable } from 'rxjs';
import { IGadget } from '../gadgets/common/gadget-common/gadget-base/gadget.model';
import { IBoardRepository } from './board-repository.model';
import { IBoard, IRow } from './board.model';

/**
 * The Angular host's boards: core's `HostBoardRepository` (the local first engine, IndexedDB, the
 * `localStorage` migration, and sync once signed in), shared with the React host (INC-01d4b).
 *
 * Its answers now arrive after IndexedDB answers, not at once as localStorage's did, and a zoneless
 * app redraws only when told. So every answer is followed by one coalesced `tick()`, the way the
 * event service does, and no screen has to change.
 */
@Injectable({ providedIn: 'root' })
export class SyncedBoardRepository implements IBoardRepository {
  readonly boards = new HostBoardRepository<IGadget>(() => IndexedDbBoardStore.open(), localStorage);
  private tickScheduled = false;

  constructor(private readonly appRef: ApplicationRef) {}

  getBoards(): Observable<IBoard[]> {
    return this.settle(this.boards.getBoards() as Promise<IBoard[]>);
  }

  getBoard(boardId: number): Observable<IBoard | undefined> {
    return this.settle(this.boards.getBoard(boardId) as Promise<IBoard | undefined>);
  }

  getLastSelectedBoardId(): Observable<number> {
    return this.settle(this.boards.getLastSelectedBoardId());
  }

  setLastSelectedBoardId(boardId: number): Observable<void> {
    return this.settle(this.boards.setLastSelectedBoardId(boardId));
  }

  createBoard(board: IBoard, pairWithExistingBoardId?: number): Observable<IBoard> {
    return this.settle(this.boards.createBoard(board, pairWithExistingBoardId) as Promise<IBoard>);
  }

  updateBoardMeta(boardId: number, meta: { title: string; description: string; icon: string }): Observable<void> {
    return this.settle(this.boards.updateBoardMeta(boardId, meta));
  }

  deleteBoard(boardId: number): Observable<{ affectedBoardIds: number[] }> {
    return this.settle(this.boards.deleteBoard(boardId));
  }

  replaceBoardRows(boardId: number, rows: IRow[], structure?: string): Observable<void> {
    return this.settle(this.boards.replaceBoardRows(boardId, rows, structure));
  }

  updateBoardContentWidth(boardId: number, contentWidth: string): Observable<void> {
    return this.settle(this.boards.updateBoardContentWidth(boardId, contentWidth));
  }

  addGadget(boardId: number, rowIndex: number, columnIndex: number, gadgetTemplate: IGadget): Observable<IGadget> {
    return this.settle(this.boards.addGadget(boardId, rowIndex, columnIndex, gadgetTemplate));
  }

  removeGadget(instanceId: number): Observable<void> {
    return this.settle(this.boards.removeGadget(instanceId));
  }

  updateGadgetProperties(instanceId: number, propertiesJSON: string): Observable<void> {
    return this.settle(this.boards.updateGadgetProperties(instanceId, propertiesJSON));
  }

  /** The answer, then a redraw once the subscriber has used it. */
  private settle<T>(answer: Promise<T>): Observable<T> {
    return new Observable<T>((subscriber) => {
      answer.then(
        (value) => {
          subscriber.next(value);
          subscriber.complete();
          this.scheduleTick();
        },
        (error) => subscriber.error(error)
      );
    });
  }

  private scheduleTick(): void {
    if (this.tickScheduled) return;
    this.tickScheduled = true;
    queueMicrotask(() => {
      this.tickScheduled = false;
      if (!this.appRef.destroyed) this.appRef.tick();
    });
  }
}
