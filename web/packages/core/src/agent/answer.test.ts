import assert from "node:assert/strict";
import { describe, it } from "node:test";

import { ProblemError } from "../problem/problem.js";
import { AnswerClient, answerConfig, canPin, canRefresh, type AnswerResource, type PinnedAnswerResource } from "./answer.js";
import { resolveUiPart } from "./ui-part-resolvers.js";
import { FakeAgentActions } from "./fake-agent-actions.test-support.js";

const answer: AnswerResource = {
  id: "a1",
  href: "/answer/a1",
  question: "Is my fiber up?",
  gadget: {
    type: "StatisticComponent",
    title: "Fiber connection",
    properties: {
      gadget: {
        componentType: "StatisticComponent",
        title: "Fiber connection",
        propertyPages: [{ properties: [{ key: "statLabel", value: "Main office fiber" }, { key: "title", value: "Old" }] }],
      },
      dataSource: { "@type": "RestSource", endpoint: { id: "demo-fiber" } },
    },
  },
  value: { value: "Down", label: "Fiber 1 Gbps" },
  answeredAt: "2026-12-22T01:00:00Z",
  _links: { self: { href: "/answer/a1" }, "arm:pin": { href: "/answer/a1/pin" } },
};

const pinned: PinnedAnswerResource = {
  id: "p1",
  href: "/pinnedAnswer/p1",
  question: "Is my fiber up?",
  state: "FRESH",
  value: { value: "Down" },
  refreshedAt: "2026-12-22T01:00:00Z",
  answer: { id: "a1", href: "/answer/a1" },
  board: { id: "b1", href: "/board/b1" },
  gadgetInstance: { id: "g1", href: "/gadgetInstance/g1" },
  _links: { self: { href: "/pinnedAnswer/p1" }, "arm:refresh": { href: "/pinnedAnswer/p1/refresh" } },
};

describe("answers in the panel", () => {
  it("resolves an answer part to the answer's href", async () => {
    const part = await resolveUiPart(
      { id: 1, type: "component", componentType: "answer", payload: JSON.stringify({ href: "/answer/a1", id: "a1" }) },
      new FakeAgentActions([]),
    );
    assert.equal(part.answerHref, "/answer/a1");
  });

  it("gives the element the answer's title and property values", () => {
    assert.deepEqual(answerConfig(answer), { title: "Fiber connection", statLabel: "Main office fiber" });
  });

  it("offers pin and refresh exactly when the links do", () => {
    assert.equal(canPin(answer), true);
    assert.equal(canPin({ ...answer, _links: { "arm:pinnedAnswer": { href: "/pinnedAnswer/p1" } } }), false);
    assert.equal(canRefresh(pinned), true);
    assert.equal(canRefresh({ ...pinned, state: "REFRESHING", _links: {} }), false);
  });

  it("pins through the answer's own link, to the board on screen, and reports a refusal as a problem", async () => {
    const calls: { url: string; method: string; body?: string; csrf?: string }[] = [];
    const client = new AnswerClient({
      baseUrl: "",
      headers: (method): Record<string, string> => (method === "POST" ? { "X-XSRF-TOKEN": "t" } : {}),
      fetch: async (url, init) => {
        calls.push({
          url: String(url),
          method: init?.method ?? "GET",
          body: init?.body as string | undefined,
          csrf: (init?.headers as Record<string, string>)["X-XSRF-TOKEN"],
        });
        if (calls.length === 1) {
          return new Response(JSON.stringify(pinned), { status: 201 });
        }
        return new Response(
          JSON.stringify({ type: "https://jayhamilton.github.io/armature/problems/answer-already-pinned", title: "Already pinned", status: 409 }),
          { status: 409, headers: { "Content-Type": "application/problem+json" } },
        );
      },
    });

    assert.equal((await client.pin(answer, "b1")).state, "FRESH");
    assert.deepEqual(calls[0], { url: "/answer/a1/pin", method: "POST", body: '{"board":{"id":"b1"}}', csrf: "t" });
    await assert.rejects(client.pin(answer), (error: unknown) => error instanceof ProblemError);
    assert.equal(calls[1]?.body, undefined);
    await assert.rejects(client.pin({ ...answer, _links: {} }), /no pin/);
  });
});
