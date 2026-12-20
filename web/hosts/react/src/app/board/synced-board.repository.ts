import {
  BoardSync,
  gadgetProperties,
  IndexedDbBoardStore,
  MemoryBoardStore,
  migrateLegacyBoards,
  numberOf,
  replaceRows,
  toHostBoard,
  type BoardCopy,
  type BoardPreferences,
  type BoardStore,
  type LegacyBoardCollection,
} from '@armature/core';
import { from, type Observable } from 'rxjs';
import type { IGadget, IPropertyPage } from '../gadgets/common/gadget-common/gadget-base/gadget.model';
import type { IBoardRepository } from './board-repository.model';
import { Hiearchy, type IBoard, type IRow, type ITab } from './board.model';

/** Where armature-ui and earlier versions of this host kept every board, as one blob. */
const LEGACY_KEY = 'boardCollection';
/** What stays in this browser and is not part of a board: tabs, the board shown last, list order. */
const PREFERENCES_KEY = 'boardPreferences';

/**
 * Boards on the local first engine in `@armature/core` (INC-01d2): every change goes through
 * `BoardSync`, whose copies and outbox live in IndexedDB. There is no backend yet, so the engine is
 * standalone; INC-01d3 gives it one, and the outbox then carries everything made here to the server.
 *
 * The host's board model stays as it was (numeric ids, tabs, whole gadget objects); `toHostBoard`
 * and `replaceRows` in core map it onto board copies (SPEC-INC-01d, decisions 8 to 10).
 *
 * Writes run one after another and every read waits for them, so a screen that changes a board and
 * reads it back sees its own change, as it did with synchronous localStorage (decision 11).
 */
class SyncedBoardRepository implements IBoardRepository {
  private sync!: BoardSync;
  private preferences: BoardPreferences = readPreferences();
  private queue: Promise<unknown>;
  private lastAddAt = 0;

  constructor(openStore: () => Promise<BoardStore>) {
    this.queue = this.start(openStore);
  }

  getBoards(): Observable<IBoard[]> {
    return this.run(() => this.hostBoards());
  }

  getBoard(boardId: number): Observable<IBoard | undefined> {
    return this.run(async () => (await this.hostBoards()).find((board) => board.id === boardId));
  }

  getLastSelectedBoardId(): Observable<number> {
    return this.run(async () => this.preferences.lastSelectedBoard);
  }

  setLastSelectedBoardId(boardId: number): Observable<void> {
    return this.run(async () => {
      this.savePreferences({ ...this.preferences, lastSelectedBoard: boardId });
    });
  }

  createBoard(board: IBoard, pairWithExistingBoardId?: number): Observable<IBoard> {
    return this.run(async () => {
      const boardId = await this.sync.createBoard(
        {
          title: board.title,
          description: board.description ?? '',
          icon: board.icon || 'dashboard',
          ...(board.contentWidth === undefined ? {} : { contentWidth: board.contentWidth }),
        },
        board.rows.map((row) => row.structure || board.structure)
      );
      const id = numberOf(boardId);
      const tabs: ITab[] = [{ title: board.title, id }];
      const tabsByBoard = { ...this.preferences.tabs };
      if (pairWithExistingBoardId != null && (await this.copyOf(pairWithExistingBoardId))) {
        const existing = await this.copyOf(pairWithExistingBoardId);
        tabs.push({ title: existing!.board.title, id: pairWithExistingBoardId });
        tabsByBoard[String(pairWithExistingBoardId)] = { relationship: Hiearchy.CHILD, tabs };
      }
      tabsByBoard[String(id)] = { relationship: Hiearchy.PARENT, tabs };
      this.savePreferences({
        lastSelectedBoard: id,
        tabs: tabsByBoard,
        order: [...this.preferences.order, id],
      });
      return toHostBoard<IGadget>((await this.sync.board(boardId))!, this.preferences) as IBoard;
    });
  }

  updateBoardMeta(boardId: number, meta: { title: string; description: string; icon: string }): Observable<void> {
    return this.run(async () => {
      const copy = await this.copyOf(boardId);
      if (!copy) return;
      await this.sync.describeBoard(copy.board.id, {
        title: meta.title,
        description: meta.description,
        icon: meta.icon || copy.board.icon || 'dashboard',
      });
      // Tabs carry a copy of each paired board's title, so a rename is replayed into every tab list.
      const tabs = Object.fromEntries(
        Object.entries(this.preferences.tabs).map(([key, entry]) => [
          key,
          { ...entry, tabs: entry.tabs.map((tab) => (tab.id === boardId ? { ...tab, title: meta.title } : tab)) },
        ])
      );
      this.savePreferences({ ...this.preferences, tabs });
    });
  }

  deleteBoard(boardId: number): Observable<{ affectedBoardIds: number[] }> {
    return this.run(async () => {
      const copy = await this.copyOf(boardId);
      if (copy) await this.sync.deleteBoard(copy.board.id);

      const order = this.preferences.order.filter((id) => id !== boardId);
      const affectedBoardIds: number[] = [];
      const tabs: BoardPreferences['tabs'] = {};
      for (const [key, entry] of Object.entries(this.preferences.tabs)) {
        if (Number(key) === boardId) continue;
        if (entry.tabs.some((tab) => tab.id === boardId)) {
          affectedBoardIds.push(Number(key));
          tabs[key] = { relationship: Hiearchy.PARENT, tabs: entry.tabs.filter((tab) => tab.id !== boardId) };
        } else {
          tabs[key] = entry;
        }
      }
      // As before, the newest board is shown next: the last in the order boards were made.
      const remaining = (await this.hostBoards()).map((board) => board.id);
      const lastSelectedBoard =
        this.preferences.lastSelectedBoard === boardId
          ? (remaining.at(-1) ?? 0)
          : this.preferences.lastSelectedBoard;
      this.savePreferences({ lastSelectedBoard, tabs, order });
      return { affectedBoardIds };
    });
  }

  replaceBoardRows(boardId: number, rows: IRow[], structure?: string): Observable<void> {
    return this.run(async () => {
      const copy = await this.copyOf(boardId);
      if (!copy) return;
      await replaceRows(this.sync, copy, rows, structure ?? copy.board.rows[0]?.structure);
    });
  }

  updateBoardContentWidth(boardId: number, contentWidth: string): Observable<void> {
    return this.run(async () => {
      const copy = await this.copyOf(boardId);
      if (copy) await this.sync.describeBoard(copy.board.id, { contentWidth });
    });
  }

  addGadget(boardId: number, rowIndex: number, columnIndex: number, gadgetTemplate: IGadget): Observable<IGadget> {
    // A guard against the duplicate add that armature-ui guarded against at the same place: a second add
    // within a second of the last one is ignored.
    if (Date.now() - this.lastAddAt < 1000) {
      return from(Promise.resolve(gadgetTemplate));
    }
    this.lastAddAt = Date.now();
    return this.run(async () => {
      const copy = await this.copyOf(boardId);
      const row = copy?.board.rows[rowIndex];
      if (!copy || !row || columnIndex >= row.columns.length) {
        throw new Error(`addGadget: board ${boardId} has no row ${rowIndex}/column ${columnIndex}`);
      }
      const gadgetId = await this.sync.placeGadget(copy.board.id, {
        type: gadgetTemplate.componentType,
        title: gadgetTemplate.title,
        rowId: row.id,
        column: columnIndex,
        properties: gadgetProperties(gadgetTemplate),
      });
      return { ...structuredClone(gadgetTemplate), instanceId: numberOf(gadgetId) };
    });
  }

  removeGadget(instanceId: number): Observable<void> {
    return this.run(async () => {
      const found = await this.gadgetOf(instanceId);
      if (found) await this.sync.removeGadget(found.copy.board.id, found.gadgetId);
    });
  }

  updateGadgetProperties(instanceId: number, propertiesJSON: string): Observable<void> {
    return this.run(async () => {
      const found = await this.gadgetOf(instanceId);
      if (!found) return;
      const gadget = structuredClone(found.gadget);
      applyProperties(propertiesJSON, gadget);
      await this.sync.changeGadget(found.copy.board.id, found.gadgetId, {
        title: gadget.title,
        properties: gadgetProperties(gadget),
      });
    });
  }

  /** Opens the store, and on first start moves the boards the old version kept in localStorage. */
  private async start(openStore: () => Promise<BoardStore>): Promise<void> {
    let store: BoardStore;
    try {
      store = await openStore();
    } catch {
      // A browser that refuses IndexedDB (some private windows) still gets a working board, for this visit.
      store = new MemoryBoardStore();
    }
    this.sync = new BoardSync(store, undefined);
    const legacy = localStorage.getItem(LEGACY_KEY);
    if (legacy) {
      const collection = JSON.parse(legacy) as LegacyBoardCollection;
      this.savePreferences(await migrateLegacyBoards(this.sync, collection));
      // Removed only once every board is in, so an interrupted move starts again next time.
      localStorage.removeItem(LEGACY_KEY);
    }
  }

  private run<T>(work: () => Promise<T>): Observable<T> {
    const result = this.queue.then(work);
    this.queue = result.catch(() => undefined);
    return from(result);
  }

  private async hostBoards(): Promise<IBoard[]> {
    const position = (id: number) => {
      const index = this.preferences.order.indexOf(id);
      return index < 0 ? Number.MAX_SAFE_INTEGER : index;
    };
    return (await this.sync.boards())
      .map((copy) => toHostBoard<IGadget>(copy, this.preferences) as IBoard)
      .sort((a, b) => position(a.id) - position(b.id) || a.id - b.id);
  }

  private async copyOf(boardId: number): Promise<BoardCopy | undefined> {
    return (await this.sync.boards()).find((copy) => numberOf(copy.board.id) === boardId);
  }

  private async gadgetOf(instanceId: number) {
    for (const copy of await this.sync.boards()) {
      const instance = copy.gadgets.find((gadget) => numberOf(gadget.id) === instanceId);
      const gadget = (instance?.properties as { gadget?: IGadget } | undefined)?.gadget;
      if (instance && gadget) {
        return { copy, gadgetId: instance.id, gadget: { ...gadget, instanceId } };
      }
    }
    return undefined;
  }

  private savePreferences(preferences: BoardPreferences): void {
    this.preferences = preferences;
    localStorage.setItem(PREFERENCES_KEY, JSON.stringify(preferences));
  }
}

function readPreferences(): BoardPreferences {
  const raw = localStorage.getItem(PREFERENCES_KEY);
  return raw ? (JSON.parse(raw) as BoardPreferences) : { lastSelectedBoard: -1, tabs: {}, order: [] };
}

/** Copies the values of a property page form onto the gadget, as the localStorage repository did. */
function applyProperties(propertiesJSON: string, gadget: IGadget): void {
  const updated = JSON.parse(propertiesJSON);
  gadget.propertyPages.forEach((propertyPage: IPropertyPage) => {
    propertyPage.properties.forEach((property) => {
      if (!Object.prototype.hasOwnProperty.call(updated, property.key)) return;
      property.value = updated[property.key];
      if (property.key === 'title') gadget.title = updated['title'];
      if (property.key === 'subtitle') gadget.subtitle = updated['subtitle'];
    });
  });
}

export const boardRepository: IBoardRepository = new SyncedBoardRepository(() => IndexedDbBoardStore.open());
