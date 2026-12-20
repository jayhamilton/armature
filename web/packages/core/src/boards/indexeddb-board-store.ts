import type { BoardCopy, BoardStore, PendingChange } from "./board-store.js";

/** The database, its version, and its two object stores. */
const DATABASE = "armature-boards";
const VERSION = 1;
const COPIES = "copies";
const OUTBOX = "outbox";

/**
 * Local copies and the outbox in the browser's IndexedDB (plan, principle 6): what a host keeps between
 * visits, and what survives going offline. Copies are keyed by board id; outbox entries by an
 * auto-incremented `seq`, so they come back in the order they were made.
 *
 * Node has no IndexedDB, so this adapter is checked in a real browser by the hosts' conformance suite
 * (SPEC-INC-01d, decision 6); `MemoryBoardStore` is the one node tests use.
 *
 * @pattern Adapter
 * @role Adapter
 */
export class IndexedDbBoardStore implements BoardStore {
  private constructor(private readonly db: IDBDatabase) {}

  /** Opens (and on first use creates) the database. */
  static async open(factory: IDBFactory = globalThis.indexedDB, name = DATABASE): Promise<IndexedDbBoardStore> {
    const request = factory.open(name, VERSION);
    request.onupgradeneeded = () => {
      const db = request.result;
      if (!db.objectStoreNames.contains(COPIES)) {
        db.createObjectStore(COPIES, { keyPath: "board.id" });
      }
      if (!db.objectStoreNames.contains(OUTBOX)) {
        db.createObjectStore(OUTBOX, { keyPath: "seq", autoIncrement: true }).createIndex("boardId", "boardId");
      }
    };
    return new IndexedDbBoardStore(await done(request));
  }

  async copies(): Promise<BoardCopy[]> {
    return done(this.store(COPIES, "readonly").getAll() as IDBRequest<BoardCopy[]>);
  }

  async copy(boardId: string): Promise<BoardCopy | undefined> {
    return done(this.store(COPIES, "readonly").get(boardId) as IDBRequest<BoardCopy | undefined>);
  }

  async put(copy: BoardCopy): Promise<void> {
    await done(this.store(COPIES, "readwrite").put(copy));
  }

  async remove(boardId: string): Promise<void> {
    await done(this.store(COPIES, "readwrite").delete(boardId));
  }

  async pending(): Promise<PendingChange[]> {
    return done(this.store(OUTBOX, "readonly").getAll() as IDBRequest<PendingChange[]>);
  }

  async enqueue(change: Omit<PendingChange, "seq">): Promise<PendingChange> {
    const seq = (await done(this.store(OUTBOX, "readwrite").add(change))) as number;
    return { ...change, seq };
  }

  async dequeue(seq: number): Promise<void> {
    await done(this.store(OUTBOX, "readwrite").delete(seq));
  }

  async dropPending(boardId: string): Promise<void> {
    const keys = await done(this.store(OUTBOX, "readwrite").index("boardId").getAllKeys(boardId));
    const outbox = this.store(OUTBOX, "readwrite");
    await Promise.all(keys.map((key) => done(outbox.delete(key))));
  }

  /** Closes the database, so a test or a page can delete it. */
  close(): void {
    this.db.close();
  }

  private store(name: string, mode: IDBTransactionMode): IDBObjectStore {
    return this.db.transaction(name, mode).objectStore(name);
  }
}

function done<T>(request: IDBRequest<T>): Promise<T> {
  return new Promise((resolve, reject) => {
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
}
