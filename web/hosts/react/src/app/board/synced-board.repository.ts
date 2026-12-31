import { HostBoardRepository, IndexedDbBoardStore } from '@armature/core';
import { from, type Observable } from 'rxjs';
import type { IGadget } from '../gadgets/common/gadget-common/gadget-base/gadget.model';
import type { IBoardRepository } from './board-repository.model';
import type { IBoard, IRow } from './board.model';

/**
 * The React host's boards: core's `HostBoardRepository` (the local first engine, IndexedDB, the
 * `localStorage` migration, and sync once signed in; INC-01d2 to INC-01d4a), as the `Observable`s the
 * screens already use. Every host wraps the same repository, so they behave the same.
 */
class SyncedBoardRepository implements IBoardRepository {
  constructor(readonly boards: HostBoardRepository<IGadget>) {}

  getBoards(): Observable<IBoard[]> {
    return from(this.boards.getBoards()) as Observable<IBoard[]>;
  }

  getBoard(boardId: number): Observable<IBoard | undefined> {
    return from(this.boards.getBoard(boardId)) as Observable<IBoard | undefined>;
  }

  getLastSelectedBoardId(): Observable<number> {
    return from(this.boards.getLastSelectedBoardId());
  }

  setLastSelectedBoardId(boardId: number): Observable<void> {
    return from(this.boards.setLastSelectedBoardId(boardId));
  }

  createBoard(board: IBoard, pairWithExistingBoardId?: number): Observable<IBoard> {
    return from(this.boards.createBoard(board, pairWithExistingBoardId)) as Observable<IBoard>;
  }

  updateBoardMeta(boardId: number, meta: { title: string; description: string; icon: string }): Observable<void> {
    return from(this.boards.updateBoardMeta(boardId, meta));
  }

  deleteBoard(boardId: number): Observable<{ affectedBoardIds: number[] }> {
    return from(this.boards.deleteBoard(boardId));
  }

  replaceBoardRows(boardId: number, rows: IRow[], structure?: string): Observable<void> {
    return from(this.boards.replaceBoardRows(boardId, rows, structure));
  }

  updateBoardContentWidth(boardId: number, contentWidth: string): Observable<void> {
    return from(this.boards.updateBoardContentWidth(boardId, contentWidth));
  }

  updateBoardIllustration(boardId: number, illustration: string): Observable<void> {
    return from(this.boards.updateBoardIllustration(boardId, illustration));
  }

  addGadget(boardId: number, rowIndex: number, columnIndex: number, gadgetTemplate: IGadget): Observable<IGadget> {
    return from(this.boards.addGadget(boardId, rowIndex, columnIndex, gadgetTemplate));
  }

  removeGadget(instanceId: number): Observable<void> {
    return from(this.boards.removeGadget(instanceId));
  }

  updateGadgetProperties(instanceId: number, propertiesJSON: string): Observable<IGadget | undefined> {
    return from(this.boards.updateGadgetProperties(instanceId, propertiesJSON));
  }
}

export const boardRepository = new SyncedBoardRepository(
  new HostBoardRepository<IGadget>(() => IndexedDbBoardStore.open(), localStorage)
);
