import assert from "node:assert/strict";
import { describe, it } from "node:test";

import { FakeBoardServer } from "./fake-board-server.test-support.js";
import { HostBoardRepository } from "./host-board-repository.js";
import { HostSync, type SyncView } from "./host-sync.js";
import { MemoryBoardStore } from "./memory-board-store.js";

function environment(server: FakeBoardServer) {
  const events = new EventTarget();
  const visited: string[] = [];
  return { events, visited, cookies: () => "XSRF-TOKEN=t", navigate: (url: string) => visited.push(url), fetch: server.fetch };
}

function storage() {
  const items = new Map<string, string>();
  return { getItem: (key: string) => items.get(key) ?? null, setItem: (key: string, value: string) => void items.set(key, value), removeItem: (key: string) => void items.delete(key) };
}

/** Resolves when the indicator shows `kind`. */
function until(sync: HostSync, kind: SyncView["kind"]): Promise<SyncView> {
  return new Promise((resolve) => {
    const stop = sync.subscribe((view) => {
      if (view.kind === kind) {
        queueMicrotask(() => stop());
        resolve(view);
      }
    });
  });
}

const blank = { id: 0, title: "Budget", description: "", structure: "one_col", relationship: 0, tabs: [], rows: [{ structure: "one_col", columns: [{ gadgets: [] }] }] };

/** The controller every host wraps (INC-01d4a): connection, sync machine, pulls, and remedies. */
describe("HostSync", () => {
  it("offers sign in when the backend asks for it, and leaves for the sign in address", async () => {
    const server = new FakeBoardServer();
    server.signedOut = true;
    const env = environment(server);
    const sync = new HostSync(new HostBoardRepository(async () => new MemoryBoardStore(), storage()), env, () => undefined);
    assert.equal(await sync.connect(), "signed-out");
    await until(sync, "signed-out");
    sync.signIn();
    assert.deepEqual(env.visited, ["/oauth2/authorization/armature"]);
  });

  it("syncs once signed in, and a conflict is resolved by reapplying", async () => {
    const server = new FakeBoardServer();
    const boards = new HostBoardRepository(async () => new MemoryBoardStore(), storage());
    let redraws = 0;
    const sync = new HostSync(boards, environment(server), () => redraws++);
    assert.equal(await sync.connect(), "signed-in");
    await boards.createBoard(blank);
    await until(sync, "synced");
    await new Promise((resolve) => setTimeout(resolve, 10));
    const [boardId] = [...server.boards.keys()];
    assert.equal(server.boards.get(boardId!)!.board.title, "Budget");

    server.changeElsewhere(boardId!, "Budget 2027");
    const local = (await boards.getBoards())[0]!;
    await boards.updateBoardContentWidth(local.id, "wide");
    const conflict = await until(sync, "conflict");
    assert.ok("boardId" in conflict && conflict.boardId === boardId);
    assert.equal(await sync.titleOf(boardId!), "Budget");

    await sync.reapply(boardId!);
    await until(sync, "synced");
    await new Promise((resolve) => setTimeout(resolve, 10));
    assert.equal(server.boards.get(boardId!)!.board.contentWidth, "wide");
    assert.equal(server.boards.get(boardId!)!.board.title, "Budget 2027");
    assert.ok(redraws >= 1);
  });
});
