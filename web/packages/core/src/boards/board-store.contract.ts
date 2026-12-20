import assert from "node:assert/strict";
import { beforeEach, describe, it } from "node:test";

import type { BoardCopy, BoardStore } from "./board-store.js";

/** A small local copy, enough for the store, which never looks inside it. */
export function sampleCopy(id: string, version: number | undefined = 1): BoardCopy {
  return {
    board: { id, href: `/board/${id}`, "@type": "Board", title: `Board ${id}`, state: "DRAFT", version: version ?? 0, rows: [] },
    gadgets: [],
    version,
  };
}

/**
 * What every {@link BoardStore} adapter must do: `MemoryBoardStore` now, `IndexedDbBoardStore` in a
 * real browser from INC-01d2 (SPEC-INC-01d, decision 6).
 */
export function boardStoreContract(name: string, newStore: () => BoardStore | Promise<BoardStore>): void {
  describe(`${name} (BoardStore contract)`, () => {
    let store: BoardStore;

    beforeEach(async () => {
      store = await newStore();
    });

    it("keeps copies by board id and replaces one put again", async () => {
      await store.put(sampleCopy("a"));
      await store.put(sampleCopy("b"));
      await store.put({ ...sampleCopy("a", 2), deleted: true });
      assert.deepEqual((await store.copies()).map((copy) => copy.board.id).sort(), ["a", "b"]);
      assert.equal((await store.copy("a"))?.version, 2);
      assert.equal((await store.copy("a"))?.deleted, true);
      assert.equal(await store.copy("missing"), undefined);
    });

    it("removes a copy", async () => {
      await store.put(sampleCopy("a"));
      await store.remove("a");
      assert.equal(await store.copy("a"), undefined);
    });

    it("hands out copies the caller cannot change behind its back", async () => {
      await store.put(sampleCopy("a"));
      const copy = await store.copy("a");
      (copy!.board as { title: string }).title = "changed outside";
      assert.equal((await store.copy("a"))?.board.title, "Board a");
    });

    it("keeps the outbox in the order changes were queued", async () => {
      const first = await store.enqueue({ boardId: "a", kind: "describeBoard", args: { details: { title: "1" } } });
      const second = await store.enqueue({ boardId: "b", kind: "deleteBoard", args: {} });
      const third = await store.enqueue({ boardId: "a", kind: "describeBoard", args: { details: { title: "2" } } });
      assert.ok(first.seq < second.seq && second.seq < third.seq);
      assert.deepEqual((await store.pending()).map((change) => change.seq), [first.seq, second.seq, third.seq]);

      await store.dequeue(second.seq);
      assert.deepEqual((await store.pending()).map((change) => change.seq), [first.seq, third.seq]);

      await store.dropPending("a");
      assert.deepEqual(await store.pending(), []);
    });
  });
}
