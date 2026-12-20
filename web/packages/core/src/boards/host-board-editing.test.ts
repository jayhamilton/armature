import assert from "node:assert/strict";
import { describe, it } from "node:test";

import { BoardApi } from "./board-api.js";
import { FakeBoardServer } from "./fake-board-server.test-support.js";
import { HostBoardEditing } from "./host-board-editing.js";
import { HostBoardRepository } from "./host-board-repository.js";
import { MemoryBoardStore } from "./memory-board-store.js";

function memoryStorage() {
  const items = new Map<string, string>();
  return { getItem: (key: string) => items.get(key) ?? null, setItem: (key: string, value: string) => void items.set(key, value), removeItem: (key: string) => void items.delete(key) };
}

/** The editing controller every host wraps (SPEC-INC-02, 02c2), over the real repository and the fake server. */
describe("HostBoardEditing", () => {
  async function setUp(withheld: string[] = []) {
    const server = new FakeBoardServer();
    server.offersLinks = true;
    withheld.forEach((relation) => server.withheld.add(relation));
    const boards = new HostBoardRepository(async () => new MemoryBoardStore(), memoryStorage());
    await boards.connect(new BoardApi({ baseUrl: "", fetch: server.fetch }));
    const board = await boards.createBoard({ id: 1, title: "Review", description: "", structure: "one_col", rows: [{ columns: [{ gadgets: [] }] }], tabs: [], relationship: "parent", icon: "dashboard" } as never);
    await boards.flush();
    const editing = new HostBoardEditing(boards);
    await editing.show(board.id);
    return { server, boards, editing, boardId: board.id };
  }

  it("follows the board's links through publish and lock, and back with unlock", async () => {
    const { boards, editing, boardId } = await setUp();
    assert.deepEqual([editing.view().state, editing.view().boardState], ["open", "DRAFT"]);

    await editing.fire("publish");
    assert.equal(editing.view().state, "transitioning");
    await boards.flush();
    await editing.refresh();
    assert.deepEqual([editing.view().state, editing.view().boardState], ["open", "PUBLISHED"]);

    await editing.fire("lock");
    await boards.flush();
    await editing.refresh();
    assert.deepEqual([editing.view().state, editing.view().canChange, editing.view().boardState], ["readOnly", false, "LOCKED"]);
    assert.deepEqual([...editing.view().actions], ["remove", "share", "unlock"]);
    await assert.rejects(boards.transition(boardId, "lock"), /does not offer lock/);
  });

  it("offers no lock when the server withholds arm:lock", async () => {
    const { boards, editing } = await setUp(["arm:lock"]);
    await editing.fire("publish");
    await boards.flush();
    await editing.refresh();
    assert.ok(!editing.view().actions.has("lock"));
    assert.ok(editing.view().actions.has("archive"));
  });

  it("keeps this screen's pause across boards, and pausing changes nothing on the server", async () => {
    const { server, boards, editing } = await setUp();
    editing.togglePause();
    assert.deepEqual([editing.view().state, editing.view().paused, editing.view().canChange], ["guarded", true, false]);
    const other = await boards.createBoard({ id: 2, title: "Other", description: "", structure: "one_col", rows: [{ columns: [{ gadgets: [] }] }], tabs: [], relationship: "parent", icon: "dashboard" } as never);
    await editing.show(other.id);
    assert.equal(editing.view().state, "guarded");
    editing.togglePause();
    assert.equal(editing.view().state, "open");
    assert.ok(!server.requests.some((request) => request.endsWith("/lock")));
  });
});
