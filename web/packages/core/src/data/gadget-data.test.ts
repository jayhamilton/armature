import assert from "node:assert/strict";
import { describe, it } from "node:test";

import { ProblemError } from "../problem/problem.js";
import { BoardEventStream, type BoardStreamEvent, type EventSourceLike } from "./board-event-stream.js";
import { GadgetDataClient } from "./gadget-data.js";

const resource = { "@type": "GadgetData", value: [{ name: "Hosting", value: 120 }] };

describe("gadget data", () => {
  it("reads the data link, and asks with the ETag next time", async () => {
    const sent: (string | undefined)[] = [];
    const client = new GadgetDataClient({
      baseUrl: "",
      fetch: async (_url, init) => {
        const etag = (init?.headers as Record<string, string>)["If-None-Match"];
        sent.push(etag);
        return etag ? new Response(null, { status: 304 }) : new Response(JSON.stringify(resource), { status: 200, headers: { ETag: '"a1"' } });
      },
    });
    assert.deepEqual((await client.read("/gadgetInstance/g1/data"))?.value, resource.value);
    assert.deepEqual((await client.read("/gadgetInstance/g1/data"))?.value, resource.value);
    assert.deepEqual(sent, [undefined, '"a1"']);
  });

  it("answers nothing for a gadget without a source, and a problem for a source that failed", async () => {
    const answers = [
      new Response("{}", { status: 404, headers: { "Content-Type": "application/problem+json" } }),
      new Response(JSON.stringify({ type: "https://jayhamilton.github.io/armature/problems/data-source-unavailable", title: "x", status: 502 }), {
        status: 502,
        headers: { "Content-Type": "application/problem+json" },
      }),
    ];
    const client = new GadgetDataClient({ baseUrl: "", fetch: async () => answers.shift() as Response });
    assert.equal(await client.read("/gadgetInstance/g1/data"), undefined);
    await assert.rejects(client.read("/gadgetInstance/g1/data"), (error: unknown) => error instanceof ProblemError && error.is("data-source-unavailable"));
  });
});

class FakeSource implements EventSourceLike {
  readonly listeners = new Map<string, (event: { data: string }) => void>();
  closed = false;
  constructor(readonly url: string) {}
  addEventListener(type: string, listener: (event: { data: string }) => void): void {
    this.listeners.set(type, listener);
  }
  close(): void {
    this.closed = true;
  }
  emit(type: string, data: unknown): void {
    this.listeners.get(type)?.({ data: JSON.stringify(data) });
  }
}

describe("a board's event stream", () => {
  it("opens one stream per board, fans its events out, and closes it after the last follower", () => {
    const sources: FakeSource[] = [];
    const stream = new BoardEventStream({ baseUrl: "/api", open: (url) => sources[sources.push(new FakeSource(url)) - 1] as FakeSource });
    const first: BoardStreamEvent[] = [];
    const second: BoardStreamEvent[] = [];
    const stopFirst = stream.follow("b 1", (event) => first.push(event));
    const stopSecond = stream.follow("b 1", (event) => second.push(event));

    assert.equal(sources.length, 1);
    assert.equal(sources[0]?.url, "/api/eventStream?board=b%201");
    sources[0]?.emit("gadget.data.changed", { gadgetInstance: { id: "g1" }, _links: { data: { href: "/gadgetInstance/g1/data" } } });
    sources[0]?.emit("reset", {});
    assert.deepEqual(first, [{ type: "gadget-data-changed", gadgetId: "g1", dataHref: "/gadgetInstance/g1/data" }, { type: "reset" }]);
    assert.deepEqual(second, first);

    stopFirst();
    assert.equal(sources[0]?.closed, false);
    stopSecond();
    assert.equal(sources[0]?.closed, true);
    assert.equal(stream.open, 0);
  });
});
