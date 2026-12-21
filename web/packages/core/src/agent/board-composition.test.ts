import assert from "node:assert/strict";
import { describe, it } from "node:test";

import { ProblemError } from "../problem/problem.js";
import {
  compositionActions,
  CompositionClient,
  describeChange,
  type BoardCompositionResource,
} from "./board-composition.js";
import { resolveUiPart } from "./ui-part-resolvers.js";
import { boardWith, FakeAgentActions } from "./fake-agent-actions.test-support.js";

const proposed: BoardCompositionResource = {
  id: "c1",
  href: "/boardComposition/c1",
  state: "PROPOSED",
  newBoard: true,
  proposal: { title: "Sales" },
  changes: [
    { op: "addRow", row: "r1", to: "two_col_equal" },
    { op: "addGadget", row: "r1", gadget: "g1", title: "Revenue" },
  ],
  _links: {
    self: { href: "/boardComposition/c1" },
    "arm:apply": { href: "/boardComposition/c1/apply" },
    "arm:reject": { href: "/boardComposition/c1/reject" },
  },
};

describe("board compositions in the panel", () => {
  it("offers exactly the actions its links offer", () => {
    assert.deepEqual(compositionActions(proposed), ["apply", "reject"]);
    assert.deepEqual(compositionActions({ ...proposed, _links: {} }), []);
  });

  it("says each change in plain words", () => {
    assert.deepEqual(proposed.changes.map(describeChange), ["Adds a row with two equal columns", 'Adds "Revenue"']);
    assert.equal(describeChange({ op: "retitleBoard", from: "Old", to: "New" }), 'Renames the board to "New"');
  });

  it("follows the composition's own link, and reports a refusal as a problem", async () => {
    const calls: { url: string; method: string; csrf?: string }[] = [];
    const client = new CompositionClient({
      baseUrl: "",
      headers: (method): Record<string, string> => (method === "POST" ? { "X-XSRF-TOKEN": "t" } : {}),
      fetch: async (url, init) => {
        calls.push({ url: String(url), method: init?.method ?? "GET", csrf: (init?.headers as Record<string, string>)["X-XSRF-TOKEN"] });
        if (calls.length === 1) {
          return new Response(JSON.stringify({ ...proposed, state: "APPLIED" }), { status: 200 });
        }
        return new Response(
          JSON.stringify({ type: "https://jayhamilton.github.io/armature/problems/composition-out-of-date", title: "Out of date", status: 409 }),
          { status: 409, headers: { "Content-Type": "application/problem+json" } },
        );
      },
    });

    assert.equal((await client.take(proposed, "apply")).state, "APPLIED");
    assert.deepEqual(calls[0], { url: "/boardComposition/c1/apply", method: "POST", csrf: "t" });
    await assert.rejects(client.take(proposed, "reject"), (error) => error instanceof ProblemError && error.is("composition-out-of-date"));
    await assert.rejects(client.take(proposed, "undo"), /offers no undo/);
  });

  it("resolves a board-composition part to the proposal's href and changes nothing", async () => {
    const actions = new FakeAgentActions([], boardWith());
    const resolved = await resolveUiPart(
      { id: 1, type: "component", componentType: "board-composition", payload: '{"href":"/boardComposition/c1","id":"c1"}' },
      actions,
    );
    assert.equal(resolved.compositionHref, "/boardComposition/c1");
    assert.deepEqual(actions.calls, []);
  });
});
