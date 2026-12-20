import assert from "node:assert/strict";
import { beforeEach, describe, it } from "node:test";

import { boardActions } from "./board-actions.js";
import { BoardApi } from "./board-api.js";
import { BoardSync } from "./board-sync.js";
import { FakeBoardServer } from "./fake-board-server.test-support.js";
import { MemoryBoardStore } from "./memory-board-store.js";

/** Links in the local copy and transitions as queued changes (SPEC-INC-02, 02c1). */
describe("board links and transitions", () => {
  let server: FakeBoardServer;
  let laptop: BoardSync;
  let phone: BoardSync;

  beforeEach(() => {
    server = new FakeBoardServer();
    server.offersLinks = true;
    const api = new BoardApi({ baseUrl: "", fetch: server.fetch });
    laptop = new BoardSync(new MemoryBoardStore(), api);
    phone = new BoardSync(new MemoryBoardStore(), api);
  });

  async function actions(sync: BoardSync, boardId: string) {
    return [...boardActions((await sync.board(boardId))!.board)];
  }

  it("offers what a board no server has seen allows, then only what its links offer", async () => {
    server.offline = true;
    const boardId = await laptop.createBoard({ title: "Plans" });
    assert.deepEqual(await actions(laptop, boardId), ["configure", "remove"]);

    server.offline = false;
    await laptop.flush();
    assert.deepEqual(await actions(laptop, boardId), ["configure", "remove", "share", "publish", "discard"]);
  });

  it("locks through the links: nothing is offered until the server answers with the new state", async () => {
    const boardId = await laptop.createBoard({ title: "Review" });
    await laptop.flush();
    await laptop.transition(boardId, "publish");
    await laptop.flush();
    assert.equal((await laptop.board(boardId))!.board.state, "PUBLISHED");

    server.offline = true;
    await laptop.transition(boardId, "lock");
    assert.equal((await laptop.board(boardId))!.board.state, "PUBLISHED");
    assert.deepEqual(await actions(laptop, boardId), []);

    server.offline = false;
    assert.deepEqual(await laptop.flush(), { status: "synced" });
    const locked = (await laptop.board(boardId))!;
    assert.equal(locked.board.state, "LOCKED");
    assert.equal(locked.version, 3);
    assert.deepEqual(await actions(laptop, boardId), ["remove", "share", "unlock"]);
    assert.ok(server.requests.includes(`POST /board/${boardId}/lock`));
  });

  it("refuses a transition the links do not offer, without queueing it", async () => {
    const boardId = await laptop.createBoard({ title: "Draft" });
    await assert.rejects(laptop.transition(boardId, "lock"), /does not offer lock/);
    await laptop.flush();
    await assert.rejects(laptop.transition(boardId, "lock"), /does not offer lock/);
    server.withheld.add("arm:publish");
    await laptop.pull();
    await assert.rejects(laptop.transition(boardId, "publish"), /does not offer publish/);
    assert.equal(server.requests.filter((request) => request.includes("/publish") || request.includes("/lock")).length, 0);
  });

  it("keeps later local edits when the server answers a transition with more still queued", async () => {
    const boardId = await laptop.createBoard({ title: "Board" });
    await laptop.flush();
    server.offline = true;
    await laptop.transition(boardId, "publish");
    await laptop.describeBoard(boardId, { title: "Board, renamed" });
    server.offline = false;
    assert.deepEqual(await laptop.flush(), { status: "synced" });
    const copy = (await laptop.board(boardId))!;
    assert.equal(copy.board.title, "Board, renamed");
    assert.equal(copy.board.state, "PUBLISHED");
    assert.ok(boardActions(copy.board).has("lock"));
  });

  it("stops a transition made on a stale copy as a conflict, and a reload brings the server's state and links", async () => {
    const boardId = await laptop.createBoard({ title: "Shared" });
    await laptop.flush();
    await laptop.transition(boardId, "publish");
    await laptop.flush();
    await phone.pull();

    server.setStateElsewhere(boardId, "LOCKED");
    await phone.transition(boardId, "archive");
    const result = await phone.flush();
    assert.equal(result.status, "conflict");

    await phone.reload(boardId);
    assert.equal((await phone.board(boardId))!.board.state, "LOCKED");
    assert.deepEqual(await actions(phone, boardId), ["remove", "share", "unlock"]);
  });

  it("stops an edit made on a copy from before the board was locked", async () => {
    const boardId = await laptop.createBoard({ title: "Frozen" });
    await laptop.flush();
    await laptop.transition(boardId, "publish");
    await laptop.flush();
    await phone.pull();
    await laptop.transition(boardId, "lock");
    await laptop.flush();

    await phone.describeBoard(boardId, { title: "Too late" });
    const result = await phone.flush();
    assert.equal(result.status, "conflict");
  });
});
