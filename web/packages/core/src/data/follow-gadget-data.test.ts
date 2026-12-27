import assert from "node:assert/strict";
import { describe, it, mock } from "node:test";

import type { SyncView } from "../boards/host-sync.js";
import { PROBLEM_TYPE_BASE, ProblemError } from "../problem/problem.js";
import type { BoardStreamEvent } from "./board-event-stream.js";
import { DatasetClient, pickableSources, type DatasetDefinition, type DatasetResource } from "./datasets.js";
import { EndpointClient, type EndpointResource } from "./endpoints.js";
import { followGadgetData, type GadgetDataState } from "./follow-gadget-data.js";
import type { GadgetDataResource } from "./gadget-data.js";

const LINK = { href: "/gadgetInstance/g/data", boardId: "b", sourceId: "plant" };

const from = (dataset: string, value: unknown) =>
  ({ "@type": "GadgetData", dataSource: { "@type": "DatasetSource", updateMode: "poll", dataset: { id: dataset } }, value }) as unknown as GadgetDataResource;

const refused = new ProblemError({ type: `${PROBLEM_TYPE_BASE}data-source-unavailable`, title: "x", status: 502, detail: "The endpoint 'Plant' answered 500." });

/** A session whose reads answer the given things in turn, the last one again and again. */
function session(...answers: (GadgetDataResource | Error | undefined)[]) {
  let changed: (event: BoardStreamEvent) => void = () => undefined;
  let view: (view: SyncView) => void = () => undefined;
  const states: GadgetDataState[] = [];
  const sync = {
    signedIn: true,
    reads: 0,
    gadgetData: () => ({
      read: async () => {
        const answer = answers[Math.min(sync.reads++, answers.length - 1)];
        if (answer instanceof Error) throw answer;
        return answer;
      },
    }),
    boardEvents: () => ({ follow: (_board: string, listener: typeof changed) => ((changed = listener), () => undefined) }),
    subscribe: (listener: typeof view) => ((view = listener), listener({ kind: "synced" }), () => true),
  };
  return {
    sync,
    states,
    show: (state: GadgetDataState) => void states.push(state),
    change: () => changed({ type: "gadget-data-changed", gadgetId: "g", dataHref: LINK.href }),
    say: (next: SyncView) => view(next),
    seen: () => states.map((state) => [state.status, state.resource?.value, state.message].filter((part) => part !== undefined)),
  };
}

const settle = () => new Promise<void>((done) => setImmediate(done));

describe("following a gadget's data", () => {
  it("has nothing to say about a gadget without a data source", () => {
    const s = session();
    followGadgetData(s.sync, undefined, s.show);
    assert.deepEqual(s.seen(), [["none"]]);
  });

  it("shows the value, and keeps it with the reason when a later read fails", async () => {
    const s = session(from("plant", 1), refused, from("plant", 2));
    const followed = followGadgetData(s.sync, LINK, s.show);
    await settle();
    s.change();
    await settle();
    followed.retry();
    await settle();
    followed.stop();
    assert.deepEqual(s.seen(), [["loading"], ["ready", 1], ["failed", 1, "The endpoint 'Plant' answered 500."], ["ready", 2]]);
  });

  it("waits for its own change to reach the server instead of showing the previous dataset's data", async () => {
    mock.timers.enable({ apis: ["setTimeout"] });
    try {
      const s = session(undefined, from("old", 1), from("plant", 2));
      const followed = followGadgetData(s.sync, LINK, s.show);
      for (const wait of [500, 1000]) {
        await settle();
        mock.timers.tick(wait);
      }
      await settle();
      followed.stop();
      assert.deepEqual(s.seen(), [["loading"], ["ready", 2]]);
    } finally {
      mock.timers.reset();
    }
  });

  it("gives up waiting, and says so", async () => {
    mock.timers.enable({ apis: ["setTimeout"] });
    try {
      const s = session(undefined);
      const followed = followGadgetData(s.sync, LINK, s.show);
      for (let i = 0; i < 6; i++) {
        await settle();
        mock.timers.tick(8000);
      }
      await settle();
      followed.stop();
      assert.equal(s.states.at(-1)?.status, "failed");
      assert.equal(s.sync.reads, 6);
    } finally {
      mock.timers.reset();
    }
  });

  it("says to sign in without a session, and reads once there is one", async () => {
    const s = session(from("plant", 1));
    s.sync.signedIn = false;
    const followed = followGadgetData(s.sync, LINK, s.show);
    s.say({ kind: "signed-out" });
    s.sync.signedIn = true;
    s.say({ kind: "synced" });
    await settle();
    followed.stop();
    assert.deepEqual(s.seen(), [["loading"], ["failed", "Sign in to see this gadget's data."], ["ready", 1]]);
  });
});

describe("the endpoints", () => {
  it("are listed, changed, and tested with the session, and a refusal is a problem", async () => {
    const sent: string[] = [];
    const answers = [
      new Response("[]", { headers: { Link: '</api/endpoints>; rel="arm:create"' } }),
      Response.json({ milliseconds: 12, value: [1], shortened: false }),
      new Response(JSON.stringify(refused.problem), { status: 502, headers: { "Content-Type": "application/problem+json" } }),
    ];
    const client = new EndpointClient({
      baseUrl: "",
      headers: (method): Record<string, string> => (method === "GET" ? {} : { "X-XSRF-TOKEN": "t" }),
      fetch: async (url, init) => {
        sent.push(`${init?.method} ${String(url)} ${(init?.headers as Record<string, string>)["X-XSRF-TOKEN"] ?? "-"}`);
        return answers.shift()!;
      },
    });
    const plant = { name: "Plant", address: "https://plant.example", description: "", tags: [], authType: "none" } as const;
    assert.deepEqual(await client.catalog(), { endpoints: [], canChange: true });
    assert.deepEqual((await client.test(plant, "e 1")).value, [1]);
    await assert.rejects(client.create(plant), /answered 500/);
    assert.deepEqual(sent, ["GET /api/endpoints -", "POST /api/endpoints/test?id=e%201 t", "POST /api/endpoints t"]);
  });
});

describe("the datasets", () => {
  it("says who may make one, and names every member of a summary, which a merge patch would otherwise keep", async () => {
    const answers = [
      new Response("[]", { headers: { Link: '</dataset>; rel="arm:create"' } }),
      Response.json({ milliseconds: 3, answer: {}, value: 4, shortened: false }),
      Response.json({ id: "d" }),
    ];
    const sent: string[] = [];
    const client = new DatasetClient({
      baseUrl: "",
      fetch: async (url, init) => {
        const body = init?.body === undefined ? "" : ` ${(init.headers as Record<string, string>)["Content-Type"]} ${JSON.stringify(JSON.parse(String(init.body)).summarize)}`;
        sent.push(`${init?.method} ${String(url)}${body}`);
        return answers.shift()!;
      },
    });
    const definition: DatasetDefinition = {
      name: "Tickets", description: "", endpoint: { id: "e" }, path: "", select: "", columns: [], summarize: { measure: "count" }, shape: "statistic", pollSeconds: 60,
    };
    assert.deepEqual(await client.catalog(), { datasets: [], canCreate: true });
    assert.equal((await client.preview(definition)).value, 4);
    await client.update("d 1", definition);
    assert.deepEqual(sent, [
      "GET /dataset?limit=100&offset=0",
      'POST /dataset/preview application/json {"measure":"count"}',
      'PATCH /dataset/d%201 application/merge-patch+json {"of":null,"by":null,"measure":"count"}',
    ]);
  });

  it("offers a gadget what it can show, and names what was picked even when it is not offered", async () => {
    const datasets = [{ id: "a", name: "By status", shape: "points" }, { id: "b", name: "Open", shape: "statistic" }] as unknown as DatasetResource[];
    const sync = {
      datasets: () => ({ catalog: async () => ({ datasets, canCreate: true }) }),
      endpoints: () => ({ catalog: async () => ({ endpoints: [{ id: "plant", name: "Plant API" }] as unknown as EndpointResource[], canChange: false }) }),
    };
    const points = (shape: string) => shape === "points";
    assert.deepEqual(await pickableSources(sync, undefined, points), { choices: [{ id: "a", name: "By status" }], pickedName: undefined });
    assert.equal((await pickableSources(sync, "b", points)).pickedName, "Open");
    assert.equal((await pickableSources(sync, "plant", points)).pickedName, "Plant API");
    assert.equal((await pickableSources(sync, "gone", points)).pickedName, undefined);
  });
});
