import assert from "node:assert/strict";
import { describe, it } from "node:test";

import { BoardApi } from "./board-api.js";
import { FakeBoardServer } from "./fake-board-server.test-support.js";
import { HostBoardRepository, type PreferenceStorage } from "./host-board-repository.js";
import type { HostBoard, HostGadget } from "./host-boards.js";
import { MemoryBoardStore } from "./memory-board-store.js";

type Gadget = HostGadget & { propertyPages: { properties: { key: string; value?: unknown }[] }[] };

function storage(seed: Record<string, string> = {}): PreferenceStorage & { items: Map<string, string> } {
  const items = new Map(Object.entries(seed));
  return {
    items,
    getItem: (key) => items.get(key) ?? null,
    setItem: (key, value) => void items.set(key, value),
    removeItem: (key) => void items.delete(key),
  };
}

const board = (title: string): HostBoard<Gadget> => ({
  id: 0,
  title,
  description: "",
  structure: "two_col_equal",
  relationship: 0,
  tabs: [],
  rows: [{ structure: "two_col_equal", columns: [{ gadgets: [] }, { gadgets: [] }] }],
});

const text: Gadget = { componentType: "TextGadget", title: "Notes", instanceId: 0, propertyPages: [{ properties: [{ key: "title", value: "Notes" }] }] };

/** The repository every host wraps (INC-01d4a): the hosts' board operations over the engine. */
describe("HostBoardRepository", () => {
  it("creates a board, places and configures a gadget, and reads them back at once", async () => {
    const prefs = storage();
    const boards = new HostBoardRepository<Gadget>(async () => new MemoryBoardStore(), prefs);
    const created = await boards.createBoard(board("Plant floor"));
    const gadget = await boards.addGadget(created.id, 0, 1, text);
    const saved = await boards.updateGadgetProperties(gadget.instanceId, JSON.stringify({ title: "Shift notes" }));
    assert.equal(saved?.title, "Shift notes");

    const [read] = await boards.getBoards();
    assert.equal(read!.title, "Plant floor");
    assert.equal(read!.rows[0]!.columns[1]!.gadgets[0]!.title, "Shift notes");
    assert.equal(await boards.getLastSelectedBoardId(), created.id);
    assert.deepEqual(JSON.parse(prefs.items.get("boardPreferences")!).order, [created.id]);
  });

  it("gives a gadget kept from before them the card's settings when its form sets one, and keeps the value", async () => {
    const boards = new HostBoardRepository<Gadget>(async () => new MemoryBoardStore(), storage());
    const created = await boards.createBoard(board("Plant floor"));
    const gadget = await boards.addGadget(created.id, 0, 0, text);
    const saved = await boards.updateGadgetProperties(gadget.instanceId, JSON.stringify({ title: "Notes", transparentBackground: true }));
    const properties = saved!.propertyPages[0]!.properties;
    assert.deepEqual(properties.map((property) => property.key), ["title", "section-card", "transparentBackground"]);
    assert.equal(properties.at(-1)!.value, true);

    const others = new HostBoardRepository<Gadget>(async () => new MemoryBoardStore(), storage());
    const another = await others.createBoard(board("Packing"));
    const untouched = await others.addGadget(another.id, 0, 0, text);
    const renamed = await others.updateGadgetProperties(untouched.instanceId, JSON.stringify({ title: "Shift notes" }));
    assert.deepEqual(renamed!.propertyPages[0]!.properties.map((property) => property.key), ["title"]);
  });

  it("moves the boards an earlier version kept in localStorage, keeping their numbers", async () => {
    const legacy = { lastSelectedBoard: 1700000000001, boardList: [{ ...board("Line one"), id: 1700000000001, tabs: [{ title: "Line one", id: 1700000000001 }] }] };
    const prefs = storage({ boardCollection: JSON.stringify(legacy) });
    const boards = new HostBoardRepository<Gadget>(async () => new MemoryBoardStore(), prefs);
    assert.deepEqual((await boards.getBoards()).map((b) => [b.id, b.title]), [[1700000000001, "Line one"]]);
    assert.equal(prefs.items.has("boardCollection"), false);
  });

  it("announces each change, sends it once connected, and pulls what changed elsewhere", async () => {
    const server = new FakeBoardServer();
    const boards = new HostBoardRepository<Gadget>(async () => new MemoryBoardStore(), storage());
    let changes = 0;
    boards.onChange(() => changes++);
    await boards.createBoard(board("Offline first"));
    assert.equal(changes, 1);
    assert.deepEqual(await boards.flush(), { status: "standalone" });

    await boards.connect(new BoardApi({ baseUrl: "", fetch: server.fetch }));
    assert.deepEqual(await boards.flush(), { status: "synced" });
    const [boardId] = [...server.boards.keys()];
    assert.equal(await boards.titleOf(boardId!), "Offline first");
    assert.equal(await boards.serverIdOf((await boards.getBoards())[0]!.id), boardId);
    assert.equal(await boards.serverIdOf(42), undefined);
    server.changeElsewhere(boardId!, "Renamed elsewhere");
    assert.equal(await boards.pull(), true);
    assert.equal((await boards.getBoards())[0]!.title, "Renamed elsewhere");
    assert.deepEqual((await boards.getBoards())[0]!.tabs.map((tab) => tab.title), ["Renamed elsewhere"]);
    assert.equal(await boards.pull(), false);
  });

  it("still works for the visit when the store cannot open", async () => {
    const boards = new HostBoardRepository<Gadget>(async () => Promise.reject(new Error("no IndexedDB")), storage());
    await boards.createBoard(board("Private window"));
    assert.equal((await boards.getBoards()).length, 1);
  });
});
