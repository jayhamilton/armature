import assert from "node:assert/strict";
import { describe, it, mock } from "node:test";

import type { SyncView } from "../boards/host-sync.js";
import { PROBLEM_TYPE_BASE, ProblemError } from "../problem/problem.js";
import type { BoardStreamEvent } from "./board-event-stream.js";
import { EndpointClient } from "./endpoints.js";
import { followGadgetData, type GadgetDataState } from "./follow-gadget-data.js";
import type { GadgetDataResource } from "./gadget-data.js";

const LINK = { href: "/gadgetInstance/g/data", boardId: "b", endpointId: "plant" };

const from = (endpoint: string, value: unknown) =>
  ({ "@type": "GadgetData", dataSource: { "@type": "RestSource", updateMode: "poll", endpoint: { id: endpoint } }, value }) as unknown as GadgetDataResource;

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

  it("waits for its own change to reach the server instead of showing the previous endpoint's data", async () => {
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
