import assert from "node:assert/strict";
import { describe, it } from "node:test";

import { boardActions, isTransition } from "./board-actions.js";

describe("boardActions", () => {
  it("reads the arm relations a board's links offer, and nothing else", () => {
    const links = { self: { href: "/board/1" }, "arm:lock": { href: "/board/1/lock" }, "arm:share": { href: "/x" }, "other:thing": { href: "/y" } };
    assert.deepEqual([...boardActions({ _links: links })], ["share", "lock"]);
  });

  it("offers configure and remove on a board no server has answered with", () => {
    assert.deepEqual([...boardActions({})], ["configure", "remove"]);
    assert.deepEqual([...boardActions({ _links: { self: { href: "/board/1" } } })], []);
  });

  it("knows which actions are transitions", () => {
    assert.ok(isTransition("unlock"));
    assert.ok(!isTransition("configure"));
  });
});
