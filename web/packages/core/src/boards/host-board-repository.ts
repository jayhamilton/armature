import type { JsonValue } from "../json-patch/json-patch.js";
import type { BoardApi } from "./board-api.js";
import type { SharingTarget } from "./sharing.js";
import { boardActions, type BoardAction, type Transition } from "./board-actions.js";
import { BoardSync } from "./board-sync.js";
import { setsCardSettings, withCardSettings } from "./card-settings.js";
import type { BoardCopy, BoardStore } from "./board-store.js";
import {
  gadgetProperties,
  hostGadgetOf,
  migrateLegacyBoards,
  numberOf,
  replaceRows,
  toHostBoard,
  type BoardPreferences,
  type HostBoard,
  type HostGadget,
  type HostRow,
  type HostTab,
  type LegacyBoardCollection,
} from "./host-boards.js";
import { MemoryBoardStore } from "./memory-board-store.js";

/** Where armature-ui and earlier versions of the hosts kept every board, as one blob. */
const LEGACY_KEY = "boardCollection";
/** What stays in this browser and is not part of a board: tabs, the board shown last, list order. */
const PREFERENCES_KEY = "boardPreferences";
/** The hosts' `Hiearchy` enum: a board's place in a pair of tabs. */
const PARENT = 0;
const CHILD = 1;

/** The part of the Web Storage API the repository uses (`localStorage` in a browser). */
export type PreferenceStorage = Pick<Storage, "getItem" | "setItem" | "removeItem">;

/** A gadget's property pages, as the hosts' configuration form fills them. */
interface PropertyPaged {
  subtitle?: string;
  propertyPages?: { properties: { key: string; value?: unknown }[] }[];
}

/**
 * The hosts' boards on the local first engine (INC-01d2, moved here from the React host in INC-01d4a
 * so every host shares it): the operations of the hosts' `IBoardRepository`, as promises, over
 * `BoardSync`. Each host wraps it in its own idiom (React: `from()`; Angular: an injectable service),
 * so the behavior is the same everywhere and is written once.
 *
 * The hosts' board model stays as it was (numeric ids, tabs, whole gadget objects); `toHostBoard` and
 * `replaceRows` map it onto board copies (SPEC-INC-01d, decisions 8 to 10). Writes run one after another
 * and every read waits for them, so a screen that changes a board and reads it back sees its own
 * change, as it did with synchronous localStorage (decision 11). The engine starts standalone; once the
 * person is signed in, {@link connect} gives it the backend (INC-01d3).
 */
export class HostBoardRepository<G extends HostGadget = HostGadget> {
  private sync!: BoardSync;
  private store!: BoardStore;
  private readonly ready: Promise<void>;
  private queue: Promise<unknown>;
  private lastAddAt = 0;
  private changed: () => void = () => undefined;
  private answered: () => void = () => undefined;
  private preferences: BoardPreferences;

  /**
   * @param openStore opens where the copies live (IndexedDB in a browser); a store that fails to open
   *   is replaced by one in memory for the visit, so the boards still work
   * @param storage where preferences live and the old blob is found (`localStorage` in a browser)
   */
  constructor(
    openStore: () => Promise<BoardStore>,
    private readonly storage: PreferenceStorage,
  ) {
    this.preferences = readPreferences(storage);
    this.ready = this.start(openStore);
    this.queue = this.ready;
  }

  /** Gives the engine the backend: from now on the outbox is sent (INC-01d3). */
  connect(api: BoardApi): Promise<void> {
    return this.ready.then(() => {
      this.sync = new BoardSync(this.store, api);
    });
  }

  /** Tells the sync controller after every change, so it can send it. */
  onChange(listener: () => void): void {
    this.changed = listener;
  }

  /**
   * Tells the screens when the server's answers changed what a board offers: a transition's new state
   * and links arrive only with the answer (SPEC-INC-02, decision 14).
   */
  onAnswered(listener: () => void): void {
    this.answered = listener;
  }

  /** Sends the outbox. Not queued behind the screens' writes: the engine keeps edits made meanwhile. */
  async flush() {
    await this.ready;
    const before = await this.standing();
    const result = await this.sync.flush();
    if ((await this.standing()) !== before) {
      this.answered();
    }
    return result;
  }

  /** Brings in what changed elsewhere; true when any board on screen may differ. */
  async pull(): Promise<boolean> {
    await this.ready;
    const before = await this.signature();
    await this.sync.pull();
    return (await this.signature()) !== before;
  }

  /** Conflict remedy: this browser's changes to the board are dropped, the server's copy taken. */
  reload(boardId: string): Promise<void> {
    return this.write(() => this.sync.reload(boardId));
  }

  /** Conflict remedy: this browser's changes are applied again to the server's copy, then sent. */
  reapply(boardId: string): Promise<Error[]> {
    return this.write(() => this.sync.reapply(boardId));
  }

  /** The title to show for a board the engine names by its id. */
  async titleOf(boardId: string): Promise<string | undefined> {
    await this.ready;
    return (await this.store.copy(boardId))?.board.title;
  }

  /** The board's id on the server (its UUID), for a link that names a board, such as pinning an answer to it. */
  serverIdOf(boardId: number): Promise<string | undefined> {
    return this.run(async () => (await this.copyOf(boardId))?.board.id);
  }

  /**
   * What the Share dialog needs for a board (SPEC-SHARE-01): its server id, where its `arm:share` link points, and
   * its owner; undefined when the board offers no `arm:share`, as a board kept only in this browser never does.
   */
  sharingOf(boardId: number): Promise<SharingTarget | undefined> {
    return this.run(async () => {
      const board = (await this.copyOf(boardId))?.board;
      const link = board?._links?.["arm:share"];
      const href = link && !Array.isArray(link) ? (link as { href?: string }).href : undefined;
      if (!board || !href) return undefined;
      return { boardId: board.id, shareHref: href, ...(board.owner ? { ownerId: board.owner.id } : {}) };
    });
  }

  getBoards(): Promise<HostBoard<G>[]> {
    return this.run(() => this.hostBoards());
  }

  getBoard(boardId: number): Promise<HostBoard<G> | undefined> {
    return this.run(async () => (await this.hostBoards()).find((board) => board.id === boardId));
  }

  getLastSelectedBoardId(): Promise<number> {
    return this.run(async () => this.preferences.lastSelectedBoard);
  }

  setLastSelectedBoardId(boardId: number): Promise<void> {
    return this.run(async () => {
      this.savePreferences({ ...this.preferences, lastSelectedBoard: boardId });
    });
  }

  createBoard(board: HostBoard<G>, pairWithExistingBoardId?: number): Promise<HostBoard<G>> {
    return this.change(async () => {
      const boardId = await this.sync.createBoard(
        {
          title: board.title,
          description: board.description ?? "",
          icon: board.icon || "dashboard",
          ...(board.contentWidth === undefined ? {} : { contentWidth: board.contentWidth }),
        },
        board.rows.map((row) => row.structure || board.structure)
      );
      const id = numberOf(boardId);
      const tabs: HostTab[] = [{ title: board.title, id }];
      const tabsByBoard = { ...this.preferences.tabs };
      if (pairWithExistingBoardId != null && (await this.copyOf(pairWithExistingBoardId))) {
        const existing = await this.copyOf(pairWithExistingBoardId);
        tabs.push({ title: existing!.board.title, id: pairWithExistingBoardId });
        tabsByBoard[String(pairWithExistingBoardId)] = { relationship: CHILD, tabs };
      }
      tabsByBoard[String(id)] = { relationship: PARENT, tabs };
      this.savePreferences({
        lastSelectedBoard: id,
        tabs: tabsByBoard,
        order: [...this.preferences.order, id],
      });
      return toHostBoard<G>((await this.sync.board(boardId))!, this.preferences);
    });
  }

  updateBoardMeta(boardId: number, meta: { title: string; description: string; icon: string }): Promise<void> {
    return this.change(async () => {
      const copy = await this.copyOf(boardId);
      if (!copy) return;
      await this.sync.describeBoard(copy.board.id, {
        title: meta.title,
        description: meta.description,
        icon: meta.icon || copy.board.icon || "dashboard",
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

  /**
   * What the person may do with a board now, from its links (SPEC-INC-02, 02c1), and the state it is
   * in; an unknown board offers nothing.
   */
  actionsOf(boardId: number): Promise<{ state: string | undefined; actions: ReadonlySet<BoardAction> }> {
    return this.run(async () => {
      const copy = await this.copyOf(boardId);
      return copy ? { state: copy.board.state, actions: boardActions(copy.board) } : { state: undefined, actions: new Set<BoardAction>() };
    });
  }

  /** Fires a lifecycle transition the board's links offer; throws for one they do not. */
  transition(boardId: number, transition: Transition): Promise<void> {
    return this.change(async () => {
      const copy = await this.copyOf(boardId);
      if (!copy) throw new Error(`no board ${boardId}`);
      await this.sync.transition(copy.board.id, transition);
    });
  }

  deleteBoard(boardId: number): Promise<{ affectedBoardIds: number[] }> {
    return this.change(async () => {
      const copy = await this.copyOf(boardId);
      if (copy) await this.sync.deleteBoard(copy.board.id);

      const order = this.preferences.order.filter((id) => id !== boardId);
      const affectedBoardIds: number[] = [];
      const tabs: BoardPreferences["tabs"] = {};
      for (const [key, entry] of Object.entries(this.preferences.tabs)) {
        if (Number(key) === boardId) continue;
        if (entry.tabs.some((tab) => tab.id === boardId)) {
          affectedBoardIds.push(Number(key));
          tabs[key] = { relationship: PARENT, tabs: entry.tabs.filter((tab) => tab.id !== boardId) };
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

  replaceBoardRows(boardId: number, rows: HostRow<G>[], structure?: string): Promise<void> {
    return this.change(async () => {
      const copy = await this.copyOf(boardId);
      if (!copy) return;
      await replaceRows(this.sync, copy, rows, structure ?? copy.board.rows[0]?.structure);
    });
  }

  updateBoardContentWidth(boardId: number, contentWidth: string): Promise<void> {
    return this.change(async () => {
      const copy = await this.copyOf(boardId);
      if (copy) await this.sync.describeBoard(copy.board.id, { contentWidth });
    });
  }

  /** Sets the picture beside the board's heading: a built in illustration, or `none` (SPEC-INC-21, 21d). */
  updateBoardIllustration(boardId: number, illustration: string): Promise<void> {
    return this.change(async () => {
      const copy = await this.copyOf(boardId);
      if (copy) await this.sync.describeBoard(copy.board.id, { illustration });
    });
  }

  addGadget(boardId: number, rowIndex: number, columnIndex: number, gadgetTemplate: G): Promise<G> {
    // A guard against the duplicate add that armature-ui guarded against at the same place: a second add
    // within a second of the last one is ignored.
    if (Date.now() - this.lastAddAt < 1000) {
      return Promise.resolve(gadgetTemplate);
    }
    this.lastAddAt = Date.now();
    return this.change(async () => {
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
      return { ...structuredClone(gadgetTemplate), instanceId: numberOf(gadgetId) } as G;
    });
  }

  removeGadget(instanceId: number): Promise<void> {
    return this.change(async () => {
      const found = await this.gadgetOf(instanceId);
      if (found) await this.sync.removeGadget(found.copy.board.id, found.gadgetId);
    });
  }

  /** Saves a gadget's configuration, and answers the gadget as saved: its data source may be another one now. */
  updateGadgetProperties(instanceId: number, propertiesJSON: string): Promise<G | undefined> {
    return this.change(async () => {
      const found = await this.gadgetOf(instanceId);
      if (!found) return undefined;
      const gadget = structuredClone(found.gadget) as G & PropertyPaged;
      applyProperties(propertiesJSON, gadget);
      await this.sync.changeGadget(found.copy.board.id, found.gadgetId, {
        title: gadget.title,
        properties: gadgetProperties(gadget),
      });
      return (await this.gadgetOf(instanceId))?.gadget;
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
    this.store = store;
    this.sync = new BoardSync(store, undefined);
    const legacy = this.storage.getItem(LEGACY_KEY);
    if (legacy) {
      const collection = JSON.parse(legacy) as LegacyBoardCollection;
      this.savePreferences(await migrateLegacyBoards(this.sync, collection));
      // Removed only once every board is in, so an interrupted move starts again next time.
      this.storage.removeItem(LEGACY_KEY);
    }
  }

  private run<T>(work: () => Promise<T>): Promise<T> {
    return this.enqueue(work);
  }

  /** A write the screens made: queued like the rest, then announced so it can be sent. */
  private change<T>(work: () => Promise<T>): Promise<T> {
    return this.write(work);
  }

  private write<T>(work: () => Promise<T>): Promise<T> {
    const result = this.enqueue(work);
    result.then(() => this.changed(), () => undefined);
    return result;
  }

  private enqueue<T>(work: () => Promise<T>): Promise<T> {
    const result = this.queue.then(work);
    this.queue = result.catch(() => undefined);
    return result;
  }

  /** Each board's state and the actions it offers; unlike the signature, a saved edit leaves it as it is. */
  private async standing(): Promise<string> {
    return (await this.sync.boards()).map((copy) => `${copy.board.id}:${copy.board.state}:${[...boardActions(copy.board)].join("+")}`).join();
  }

  private async signature(): Promise<string> {
    // State and links are in it too: a transition waiting to be sent changes them, not the version.
    return (await this.sync.boards())
      .map((copy) => `${copy.board.id}@${copy.board.version}:${copy.board.state}:${Object.keys(copy.board._links ?? {}).join("+")}`)
      .join();
  }

  private async hostBoards(): Promise<HostBoard<G>[]> {
    const position = (id: number) => {
      const index = this.preferences.order.indexOf(id);
      return index < 0 ? Number.MAX_SAFE_INTEGER : index;
    };
    const boards = (await this.sync.boards()).map((copy) => toHostBoard<G>(copy, this.preferences));
    // Tabs keep a copy of each paired board's title; a board renamed elsewhere shows its new title.
    const titles = new Map(boards.map((board) => [board.id, board.title]));
    return boards
      .map((board) => ({ ...board, tabs: board.tabs.map((tab) => ({ ...tab, title: titles.get(tab.id) ?? tab.title })) }))
      .sort((a, b) => position(a.id) - position(b.id) || a.id - b.id);
  }

  private async copyOf(boardId: number): Promise<BoardCopy | undefined> {
    return (await this.sync.boards()).find((copy) => numberOf(copy.board.id) === boardId);
  }

  private async gadgetOf(instanceId: number) {
    for (const copy of await this.sync.boards()) {
      const instance = copy.gadgets.find((gadget) => numberOf(gadget.id) === instanceId);
      const gadget = instance ? hostGadgetOf<G>(instance) : undefined;
      if (instance && gadget) {
        return { copy, gadgetId: instance.id, gadget };
      }
    }
    return undefined;
  }

  private savePreferences(preferences: BoardPreferences): void {
    this.preferences = preferences;
    this.storage.setItem(PREFERENCES_KEY, JSON.stringify(preferences));
  }
}

function readPreferences(storage: PreferenceStorage): BoardPreferences {
  const raw = storage.getItem(PREFERENCES_KEY);
  return raw ? (JSON.parse(raw) as BoardPreferences) : { lastSelectedBoard: -1, tabs: {}, order: [] };
}

/** Copies the values of a property page form onto the gadget, as the localStorage repository did. */
function applyProperties(propertiesJSON: string, gadget: HostGadget & PropertyPaged): void {
  const updated = JSON.parse(propertiesJSON) as Record<string, JsonValue>;
  // A gadget kept from before the card's settings existed gets them when its form sets them.
  if (setsCardSettings(updated)) gadget.propertyPages = withCardSettings(gadget.propertyPages);
  (gadget.propertyPages ?? []).forEach((propertyPage) => {
    propertyPage.properties.forEach((property) => {
      if (!Object.prototype.hasOwnProperty.call(updated, property.key)) return;
      property.value = updated[property.key];
      if (property.key === "title") gadget.title = updated["title"] as string;
      if (property.key === "subtitle") gadget.subtitle = updated["subtitle"] as string;
    });
  });
}

