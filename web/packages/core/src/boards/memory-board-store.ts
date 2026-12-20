import type { BoardCopy, BoardStore, PendingChange } from "./board-store.js";

/**
 * Local copies and the outbox in memory: standalone mode's store, and the one tests use. Gone when
 * the page closes.
 *
 * @pattern Adapter
 * @role Adapter
 */
export class MemoryBoardStore implements BoardStore {
  private readonly boards = new Map<string, BoardCopy>();
  private outbox: PendingChange[] = [];
  private nextSeq = 1;

  async copies(): Promise<BoardCopy[]> {
    return [...this.boards.values()].map((copy) => structuredClone(copy));
  }

  async copy(boardId: string): Promise<BoardCopy | undefined> {
    const copy = this.boards.get(boardId);
    return copy && structuredClone(copy);
  }

  async put(copy: BoardCopy): Promise<void> {
    this.boards.set(copy.board.id, structuredClone(copy));
  }

  async remove(boardId: string): Promise<void> {
    this.boards.delete(boardId);
  }

  async pending(): Promise<PendingChange[]> {
    return this.outbox.map((change) => structuredClone(change));
  }

  async enqueue(change: Omit<PendingChange, "seq">): Promise<PendingChange> {
    const queued = { ...structuredClone(change), seq: this.nextSeq++ };
    this.outbox.push(queued);
    return structuredClone(queued);
  }

  async dequeue(seq: number): Promise<void> {
    this.outbox = this.outbox.filter((change) => change.seq !== seq);
  }

  async dropPending(boardId: string): Promise<void> {
    this.outbox = this.outbox.filter((change) => change.boardId !== boardId);
  }
}
