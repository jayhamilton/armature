import assert from "node:assert/strict";
import { beforeEach, describe, it } from "node:test";

import { BoardApi } from "./board-api.js";
import { BoardSync } from "./board-sync.js";
import { FakeBoardServer } from "./fake-board-server.test-support.js";
import { MemoryBoardStore } from "./memory-board-store.js";

/** Two browsers, each with its own local store, against one server. */
describe("BoardSync", () => {
  let server: FakeBoardServer;
  let laptop: BoardSync;
  let phone: BoardSync;

  beforeEach(() => {
    server = new FakeBoardServer();
    const api = new BoardApi({ baseUrl: "", fetch: server.fetch });
    laptop = new BoardSync(new MemoryBoardStore(), api);
    phone = new BoardSync(new MemoryBoardStore(), api);
  });

  it("drops a change an earlier version queued for something that no longer exists, and sends the rest (INC-12d)", async () => {
    const store = new MemoryBoardStore();
    const desk = new BoardSync(store, new BoardApi({ baseUrl: "", fetch: server.fetch }));
    const boardId = await desk.createBoard({ title: "Old" }, ["one_col"]);
    await store.enqueue({ boardId, kind: "changeRowWidth", args: { rowId: "r", contentWidth: "narrow" } });
    await desk.describeBoard(boardId, { title: "New" });

    assert.deepEqual(await desk.flush(), { status: "synced" });
    assert.deepEqual(await store.pending(), []);
    assert.equal(server.boards.get(boardId)!.board.title, "New");
  });

  it("applies an edit at once, even offline, and a board made offline reaches another browser", async () => {
    server.offline = true;
    const boardId = await laptop.createBoard({ title: "Trip" }, ["two_col_equal"]);
    const rowId = (await laptop.board(boardId))!.board.rows[0]!.id;
    const gadgetId = await laptop.placeGadget(boardId, { type: "TextGadget", title: "Packing", rowId, column: 1 });
    await laptop.describeBoard(boardId, { title: "Trip to Lisbon" });

    const local = (await laptop.board(boardId))!;
    assert.equal(local.board.title, "Trip to Lisbon");
    assert.deepEqual(local.board.rows[0]!.columns[1]!.gadgetInstance.map((ref) => ref.id), [gadgetId]);
    assert.deepEqual(await laptop.flush(), { status: "offline" });

    server.offline = false;
    assert.deepEqual(await laptop.flush(), { status: "synced" });
    assert.equal((await laptop.board(boardId))!.version, 3);

    await phone.pull();
    const onPhone = (await phone.board(boardId))!;
    assert.equal(onPhone.board.title, "Trip to Lisbon");
    assert.deepEqual(onPhone.gadgets.map((gadget) => [gadget.id, gadget.title, gadget.column]), [[gadgetId, "Packing", 1]]);
  });

  it("sends a create again harmlessly when the first answer was lost", async () => {
    const boardId = await laptop.createBoard({ title: "Twice" });
    // The server made it, but the laptop never heard: its outbox still holds the create.
    await new BoardSync(new MemoryBoardStore(), new BoardApi({ baseUrl: "", fetch: server.fetch })).flush();
    const store = new MemoryBoardStore();
    const retry = new BoardSync(store, new BoardApi({ baseUrl: "", fetch: server.fetch }), { newId: () => boardId });
    await retry.createBoard({ title: "Twice" });
    assert.deepEqual(await retry.flush(), { status: "synced" });
    assert.deepEqual(await laptop.flush(), { status: "synced" });
    assert.equal(server.boards.size, 1);
  });

  it("stops a stale change as a conflict, and reapplies it on the current version", async () => {
    const boardId = await laptop.createBoard({ title: "Budget" });
    await laptop.flush();
    await phone.pull();

    server.changeElsewhere(boardId, "Budget 2027");
    await laptop.describeBoard(boardId, { description: "Mine" });
    const result = await laptop.flush();
    assert.equal(result.status, "conflict");
    assert.ok("problem" in result && result.problem._links?.current?.href === `/board/${boardId}`);
    assert.equal((await laptop.board(boardId))!.trouble?.kind, "conflict");

    assert.deepEqual(await laptop.reapply(boardId), []);
    const reapplied = (await laptop.board(boardId))!;
    assert.equal(reapplied.board.title, "Budget 2027");
    assert.equal(reapplied.board.description, "Mine");
    assert.equal(reapplied.trouble, undefined);

    assert.deepEqual(await laptop.flush(), { status: "synced" });
    assert.equal(server.boards.get(boardId)!.board.description, "Mine");
    assert.equal(server.boards.get(boardId)!.board.title, "Budget 2027");
  });

  it("reloads a board in conflict: drops this browser's changes and takes the server's copy", async () => {
    const boardId = await laptop.createBoard({ title: "Plan" });
    await laptop.flush();
    server.changeElsewhere(boardId, "Their plan");
    await laptop.describeBoard(boardId, { title: "My plan" });
    assert.equal((await laptop.flush()).status, "conflict");

    await laptop.reload(boardId);
    assert.equal((await laptop.board(boardId))!.board.title, "Their plan");
    assert.deepEqual(await laptop.flush(), { status: "synced" });
  });

  it("keeps other boards syncing while one waits, and reports a refused change as failed", async () => {
    const stuck = await laptop.createBoard({ title: "Stuck" });
    const fine = await laptop.createBoard({ title: "Fine" });
    await laptop.flush();
    server.refused.add(`/board/${stuck}`);
    await laptop.describeBoard(stuck, { title: "Stuck, renamed" });
    await laptop.describeBoard(fine, { title: "Fine, renamed" });

    const result = await laptop.flush();
    assert.equal(result.status, "failed");
    assert.ok("boardId" in result && result.boardId === stuck);
    assert.equal(server.boards.get(fine)!.board.title, "Fine, renamed");
    assert.equal(server.boards.get(stuck)!.board.title, "Stuck");
  });

  it("moves and removes gadgets and rows, changes a layout, and deletes a board, on both sides", async () => {
    const boardId = await laptop.createBoard({ title: "Desk" }, ["one_col", "two_col_equal"]);
    const [first, second] = (await laptop.board(boardId))!.board.rows.map((row) => row.id);
    const a = await laptop.placeGadget(boardId, { type: "TextGadget", title: "A", rowId: first!, column: 0 });
    const b = await laptop.placeGadget(boardId, { type: "TextGadget", title: "B", rowId: first!, column: 0, order: 0 });
    await laptop.changeGadget(boardId, a, { rowId: second!, column: 1, title: "A moved" });
    await laptop.removeGadget(boardId, b);
    const extra = await laptop.addRow(boardId, "three_col_equal");
    await laptop.removeRow(boardId, extra);
    await laptop.changeRowLayout(boardId, second!, "one_col");
    assert.deepEqual(await laptop.flush(), { status: "synced" });

    await phone.pull();
    const onPhone = (await phone.board(boardId))!;
    assert.deepEqual(onPhone.gadgets.map((gadget) => [gadget.title, gadget.row.id, gadget.column]), [["A moved", second, 0]]);
    assert.equal(onPhone.board.rows.length, 2);

    await phone.deleteBoard(boardId);
    assert.equal(await phone.board(boardId), undefined);
    assert.deepEqual(await phone.flush(), { status: "synced" });
    await laptop.pull();
    assert.equal(await laptop.board(boardId), undefined);
  });

  it("does nothing on the network in standalone mode", async () => {
    const standalone = new BoardSync(new MemoryBoardStore(), undefined);
    const boardId = await standalone.createBoard({ title: "Alone" });
    assert.equal((await standalone.board(boardId))!.board.title, "Alone");
    assert.deepEqual(await standalone.flush(), { status: "standalone" });
    await standalone.pull();
    assert.equal((await standalone.boards()).length, 1);
  });

  it("keeps an edit made while a change is on its way, and sends it next on the new version", async () => {
    const boardId = await laptop.createBoard({ title: "Slow" });
    await laptop.flush();
    await laptop.describeBoard(boardId, { title: "Slow, renamed" });
    let answer!: () => void;
    server.hold = new Promise((resolve) => (answer = resolve));
    const flushing = laptop.flush();
    await laptop.describeBoard(boardId, { description: "Typed while it was out" });
    answer();
    assert.deepEqual(await flushing, { status: "synced" });

    const local = (await laptop.board(boardId))!;
    assert.equal(local.board.description, "Typed while it was out");
    assert.equal(local.version, 2);
    assert.deepEqual(await laptop.flush(), { status: "synced" });
    assert.equal(server.boards.get(boardId)!.board.description, "Typed while it was out");
  });

  it("keeps an edit made while a pull waits", async () => {
    const boardId = await laptop.createBoard({ title: "Pulled" });
    await laptop.flush();
    let answer!: () => void;
    server.hold = new Promise((resolve) => (answer = resolve));
    const pulling = laptop.pull();
    await laptop.describeBoard(boardId, { title: "Changed during the pull" });
    answer();
    await pulling;
    assert.equal((await laptop.board(boardId))!.board.title, "Changed during the pull");
  });

  it("keeps changes queued, with no trouble, while the person is signed out", async () => {
    const boardId = await laptop.createBoard({ title: "Later" });
    server.signedOut = true;
    assert.deepEqual(await laptop.flush(), { status: "signed-out" });
    assert.equal((await laptop.board(boardId))!.trouble, undefined);
    server.signedOut = false;
    assert.deepEqual(await laptop.flush(), { status: "synced" });
    assert.equal(server.boards.get(boardId)!.board.title, "Later");
  });
});
