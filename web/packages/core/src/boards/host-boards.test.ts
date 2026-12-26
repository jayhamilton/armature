import assert from "node:assert/strict";
import { beforeEach, describe, it } from "node:test";

import { BoardSync } from "./board-sync.js";
import {
  gadgetProperties,
  hostGadgetOf,
  migrateLegacyBoards,
  numberOf,
  replaceRows,
  toHostBoard,
  uuidFor,
  type BoardPreferences,
  type HostBoard,
  type HostGadget,
} from "./host-boards.js";
import { MemoryBoardStore } from "./memory-board-store.js";

const NO_PREFERENCES: BoardPreferences = { lastSelectedBoard: -1, tabs: {}, order: [] };

type TestGadget = HostGadget & { propertyPages: unknown };

function gadget(instanceId: number, title: string): TestGadget {
  return { componentType: "TextGadget", title, instanceId, propertyPages: [{ properties: [{ key: "title", value: title }] }] };
}

describe("board numbers", () => {
  it("are the first 52 bits of the UUID, and a number can be kept in a new UUID", () => {
    assert.equal(numberOf("0018e7ab-cdef-4000-8000-000000000000"), 0x0018e7abcdef4);
    const legacy = 1734652800123;
    const uuid = uuidFor(legacy);
    assert.match(uuid, /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/);
    assert.equal(numberOf(uuid), legacy);
    assert.ok(Number.isSafeInteger(numberOf(crypto.randomUUID())));
  });
});

describe("the hosts' board model on the engine", () => {
  let sync: BoardSync;

  beforeEach(() => {
    sync = new BoardSync(new MemoryBoardStore(), undefined);
  });

  async function hostBoard(boardId: string): Promise<HostBoard<TestGadget>> {
    return toHostBoard<TestGadget>((await sync.board(boardId))!, NO_PREFERENCES);
  }

  async function titlesByColumn(boardId: string): Promise<string[][][]> {
    return (await hostBoard(boardId)).rows.map((row) => row.columns.map((column) => column.gadgets.map((g) => g.title)));
  }

  it("shows a board copy with its gadgets whole, numbered from their UUIDs", async () => {
    const boardId = await sync.createBoard({ title: "Ops", description: "Daily", icon: "dashboard" }, ["two_col_equal"]);
    const rowId = (await sync.board(boardId))!.board.rows[0]!.id;
    const gadgetId = await sync.placeGadget(boardId, { type: "TextGadget", title: "Notes", rowId, column: 1, properties: gadgetProperties(gadget(7, "Notes")) });

    const board = await hostBoard(boardId);
    assert.equal(board.id, numberOf(boardId));
    assert.equal(board.structure, "two_col_equal");
    assert.deepEqual(board.tabs, [{ title: "Ops", id: numberOf(boardId) }]);
    const shown = board.rows[0]!.columns[1]!.gadgets[0]!;
    assert.equal(shown.instanceId, numberOf(gadgetId));
    assert.equal(shown.componentType, "TextGadget");
    assert.deepEqual(shown.propertyPages, gadget(7, "Notes").propertyPages);
  });

  it("moves the boards of the old localStorage blob in, keeping their numbers, gadgets, and tabs", async () => {
    const preferences = await migrateLegacyBoards(sync, {
      lastSelectedBoard: 1002,
      boardList: [
        {
          id: 1001, title: "Parent", description: "", structure: "two_col_equal", relationship: 0,
          tabs: [{ title: "Parent", id: 1001 }, { title: "Child", id: 1002 }],
          rows: [{ columns: [{ gadgets: [gadget(5001, "A")] }, { gadgets: [gadget(5002, "B"), gadget(5003, "C")] }] }],
        },
        {
          id: 1002, title: "Child", description: "", structure: "one_col", relationship: 1,
          tabs: [{ title: "Parent", id: 1001 }, { title: "Child", id: 1002 }],
          rows: [{ structure: "one_col", columns: [{ gadgets: [] }] }],
        },
      ],
    });
    assert.equal(preferences.lastSelectedBoard, 1002);
    assert.equal(preferences.tabs["1002"]!.relationship, 1);
    assert.deepEqual(preferences.order, [1001, 1002]);

    const boards = (await sync.boards()).map((copy) => toHostBoard<TestGadget>(copy, preferences));
    assert.deepEqual(boards.map((board) => board.id).sort(), [1001, 1002]);
    const parent = boards.find((board) => board.id === 1001)!;
    assert.deepEqual(parent.rows[0]!.columns.map((column) => column.gadgets.map((g) => [g.instanceId, g.title])), [
      [[5001, "A"]],
      [[5002, "B"], [5003, "C"]],
    ]);
    assert.equal(parent.tabs.length, 2);
  });

  it("turns a drag and drop into gadget moves, and a layout change into row changes", async () => {
    const boardId = await sync.createBoard({ title: "Desk" }, ["two_col_equal", "one_col", "three_col_equal"]);
    const rowIds = (await sync.board(boardId))!.board.rows.map((row) => row.id);
    for (const [title, row, column] of [["A", 0, 0], ["B", 0, 0], ["C", 0, 1], ["D", 2, 2]] as const) {
      await sync.placeGadget(boardId, { type: "TextGadget", title, rowId: rowIds[row]!, column, properties: gadgetProperties(gadget(0, title)) });
    }
    assert.deepEqual(await titlesByColumn(boardId), [[["A", "B"], ["C"]], [[]], [[], [], ["D"]]]);

    // Drag B under C, and drop the middle row: the host sends the rows it now shows.
    const shown = await hostBoard(boardId);
    const [a, b] = shown.rows[0]!.columns[0]!.gadgets;
    const [c] = shown.rows[0]!.columns[1]!.gadgets;
    const [d] = shown.rows[2]!.columns[2]!.gadgets;
    await replaceRows(sync, (await sync.board(boardId))!, [
      { structure: "two_col_equal", columns: [{ gadgets: [a!] }, { gadgets: [c!, b!] }] },
      { structure: "three_col_equal", columns: [{ gadgets: [] }, { gadgets: [] }, { gadgets: [d!] }] },
    ]);
    assert.deepEqual(await titlesByColumn(boardId), [[["A"], ["C", "B"]], [[], [], ["D"]]]);

    // Shrink the second row to one column, and add a row.
    const now = await hostBoard(boardId);
    await replaceRows(sync, (await sync.board(boardId))!, [
      now.rows[0]!,
      { structure: "one_col", columns: [{ gadgets: [now.rows[1]!.columns[2]!.gadgets[0]!] }] },
      { structure: "masonry", columns: [{ gadgets: [] }, { gadgets: [] }, { gadgets: [] }, { gadgets: [] }] },
    ]);
    assert.deepEqual(await titlesByColumn(boardId), [[["A"], ["C", "B"]], [["D"]], [[], [], [], []]]);
  });

  it("keeps each row's own width, moves it with the row, and gives it back", async () => {
    const boardId = await sync.createBoard({ title: "Desk" }, ["one_col", "two_col_equal"]);
    const widths = async () => (await hostBoard(boardId)).rows.map((row) => row.contentWidth);
    const save = async (rows: HostBoard["rows"]) => replaceRows(sync, (await sync.board(boardId))!, rows);
    const [first, second] = (await hostBoard(boardId)).rows;

    await save([{ ...first!, contentWidth: "narrow" }, second!]);
    assert.deepEqual(await widths(), ["narrow", undefined]);

    const [narrow, other] = (await hostBoard(boardId)).rows;
    await save([other!, narrow!, { structure: "one_col", contentWidth: "full", columns: [{ gadgets: [] }] }]);
    assert.deepEqual(await widths(), [undefined, "narrow", "full"]);

    const rows = (await hostBoard(boardId)).rows;
    await save(rows.map(({ contentWidth: _was, ...row }) => row));
    assert.deepEqual(await widths(), [undefined, undefined, undefined]);
  });
});

describe("a gadget's data source (INC-04)", () => {
  const instance = {
    id: "0a1b2c3d-4e5f-4000-8000-000000000001",
    href: "/gadgetInstance/0a1b2c3d-4e5f-4000-8000-000000000001",
    "@type": "BarChartComponent",
    "@baseType": "GadgetInstance" as const,
    title: "Charges",
    board: { id: "b", href: "/board/b" },
    row: { id: "r", href: "/board/b/row/r" },
    column: 0,
    order: 0,
    properties: {
      gadget: { componentType: "BarChartComponent", title: "Charges", propertyPages: [{ properties: [{ key: "dataSource", value: "" }] }] },
      dataSource: { "@type": "RestSource", endpoint: { id: "demo-billing" }, path: "/appliedCustomerBillingRate", updateMode: "push" },
    },
  };

  it("carries the source and its data link on the host's gadget, and keeps the source when saved", () => {
    const gadget = hostGadgetOf<HostGadget & { propertyPages: { properties: { key: string; value: string }[] }[] }>(instance);
    assert.deepEqual(gadget?.dataLink, { href: "/gadgetInstance/0a1b2c3d-4e5f-4000-8000-000000000001/data", boardId: "b" });
    const saved = gadgetProperties(gadget as HostGadget);
    assert.deepEqual(saved["dataSource"], instance.properties.dataSource);
    assert.equal((saved["gadget"] as Record<string, unknown>)["dataLink"], undefined);
  });

  it("makes a polled REST source of an endpoint chosen in the picker, and none for a gadget without one", () => {
    const gadget = hostGadgetOf<HostGadget & { propertyPages: { properties: { key: string; value: string }[] }[] }>(instance);
    gadget!.propertyPages[0]!.properties[0]!.value = "my-endpoint";
    assert.deepEqual(gadgetProperties(gadget as HostGadget)["dataSource"], {
      "@type": "RestSource",
      endpoint: { id: "my-endpoint" },
      updateMode: "poll",
    });
    assert.equal(gadgetProperties({ componentType: "TextComponent", title: "Notes", instanceId: 1 })["dataSource"], undefined);
  });
});
