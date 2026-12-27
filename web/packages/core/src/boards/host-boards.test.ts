import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { beforeEach, describe, it } from "node:test";

import type { JsonValue } from "../json-patch/json-patch.js";
import type { GadgetInstanceResource } from "./board-resources.js";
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

/** The library both hosts carry; from dist/boards, where the compiled test runs, as from src/boards. */
const LIBRARY = JSON.parse(
  readFileSync(new URL("../../../../hosts/react/public/assets/api/library.json", import.meta.url), "utf8"),
) as (HostGadget & { propertyPages: { properties: { key: string; value: unknown }[] }[] })[];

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
    assert.deepEqual(gadget?.dataLink, { href: "/gadgetInstance/0a1b2c3d-4e5f-4000-8000-000000000001/data", boardId: "b", sourceId: "demo-billing" });
    const saved = gadgetProperties(gadget as HostGadget);
    assert.deepEqual(saved["dataSource"], instance.properties.dataSource);
    assert.equal((saved["gadget"] as Record<string, unknown>)["dataLink"], undefined);
  });

  it("makes a polled dataset source of a dataset chosen in the picker, and none for a gadget without one", () => {
    const gadget = hostGadgetOf<HostGadget & { propertyPages: { properties: { key: string; value: string }[] }[] }>(instance);
    gadget!.propertyPages[0]!.properties[0]!.value = "my-dataset";
    assert.deepEqual(gadgetProperties(gadget as HostGadget)["dataSource"], {
      "@type": "DatasetSource",
      dataset: { id: "my-dataset" },
      updateMode: "poll",
    });
    assert.equal(gadgetProperties({ componentType: "TextComponent", title: "Notes", instanceId: 1 })["dataSource"], undefined);
  });

  /** A Bar Chart as the library lists it, so its picker starts at the library's own default. */
  const barChart = (dataSource?: JsonValue): HostGadget & { propertyPages: { properties: { key: string; value: unknown }[] }[] } => {
    const entry = LIBRARY.find((candidate) => candidate.componentType === "BarChartComponent")!;
    return { ...structuredClone(entry), instanceId: 1, ...(dataSource === undefined ? {} : { dataSource }) };
  };
  const pick = (gadget: ReturnType<typeof barChart>, value: string) => {
    gadget.propertyPages.flatMap((page) => page.properties).find((property) => property.key === "dataSource")!.value = value;
    return gadget;
  };
  const polled = (id: string) => ({ "@type": "RestSource", endpoint: { id }, updateMode: "poll" });

  const dataset = (id: string) => ({ "@type": "DatasetSource", dataset: { id }, updateMode: "poll" });

  it("lets a person pick a dataset for every gadget that draws data", () => {
    const picks = LIBRARY.filter((gadget) => gadget.propertyPages.some((page) => page.properties.some((property) => property.key === "dataSource")));
    assert.deepEqual(
      picks.map((gadget) => gadget.componentType.replace("Component", "")).sort(),
      ["AreaChart", "BarChart", "BubbleChart", "LineChart", "NumberCard", "PieChart", "Statistic", "Table"],
    );
  });

  it("gives a new Bar Chart no data source, though the library's picker says manual", () => {
    assert.equal("dataSource" in gadgetProperties(barChart()), false);
  });

  it("keeps a capability's data source when the picker says manual or is empty", () => {
    const charges = { "@type": "RestSource", endpoint: { id: "demo-billing" }, path: "/appliedCustomerBillingRate", updateMode: "push", capability: "billing" };
    assert.deepEqual(gadgetProperties(barChart(charges))["dataSource"], charges);
    assert.deepEqual(gadgetProperties(pick(barChart(charges), ""))["dataSource"], charges);
    // Even one that looks just like a picked endpoint: the capability member says whose it is.
    const plain = { ...polled("demo-billing"), capability: "billing" };
    assert.deepEqual(gadgetProperties(barChart(plain))["dataSource"], plain);
  });

  it("shows no data source picker on a gadget whose data comes from a capability, and still keeps its source", () => {
    const charges = { "@type": "RestSource", endpoint: { id: "demo-billing" }, path: "/charges", updateMode: "push", capability: "billing" };
    const shown = hostGadgetOf<ReturnType<typeof barChart>>({ ...instance, properties: gadgetProperties(barChart(charges)) } as unknown as GadgetInstanceResource)!;
    assert.equal(shown.propertyPages.flatMap((page) => page.properties).some((property) => property.key === "dataSource"), false);
    assert.deepEqual(gadgetProperties(shown)["dataSource"], charges);
  });

  it("keeps a source the picker did not make when the picker says manual", () => {
    const shaped = { "@type": "RestSource", endpoint: { id: "demo-billing" }, path: "/appliedCustomerBillingRate", updateMode: "push" };
    assert.deepEqual(gadgetProperties(barChart(shaped))["dataSource"], shaped);
    const typed = { "@type": "StaticJsonSource", value: [1, 2] };
    assert.deepEqual(gadgetProperties(barChart(typed))["dataSource"], typed);
  });

  const saved = (properties: Record<string, JsonValue>) =>
    hostGadgetOf<ReturnType<typeof barChart>>({ ...instance, properties } as unknown as GadgetInstanceResource)!;

  it("removes a picked dataset when the picker goes back to manual", () => {
    const picked = gadgetProperties(pick(barChart(), "tickets"));
    assert.deepEqual(picked["dataSource"], dataset("tickets"));
    assert.equal(saved(picked).dataLink?.sourceId, "tickets");
    assert.deepEqual(gadgetProperties(saved(picked))["dataSource"], dataset("tickets"));
    assert.equal("dataSource" in gadgetProperties(pick(saved(picked), "manual")), false);
  });

  it("keeps an endpoint picked before there were datasets, until something else is picked", () => {
    const old = gadgetProperties(pick(barChart(polled("plant")), "plant"));
    assert.deepEqual(old["dataSource"], polled("plant"));
    assert.deepEqual(gadgetProperties(pick(saved(old), "tickets"))["dataSource"], dataset("tickets"));
    assert.equal("dataSource" in gadgetProperties(pick(saved(old), "manual")), false);
  });

  it("shows and keeps the dataset of a gadget the assistant made, whose own picker says manual", () => {
    const made = saved({ gadget: JSON.parse(JSON.stringify(barChart())) as JsonValue, dataSource: dataset("tickets") });
    const picker = made.propertyPages.flatMap((page) => page.properties).find((property) => property.key === "dataSource");
    assert.equal(picker?.value, "tickets");
    assert.deepEqual(gadgetProperties(made)["dataSource"], dataset("tickets"));
  });

  it("drops the source an earlier version saved for the endpoint manual", () => {
    assert.equal("dataSource" in gadgetProperties(barChart(polled("manual"))), false);
  });
});
