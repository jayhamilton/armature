import assert from "node:assert/strict";
import { describe, it } from "node:test";

import { boardIllustration, NO_ILLUSTRATION, PICKED_ILLUSTRATIONS } from "./board-illustration.js";

describe("a board's illustration", () => {
  it("is the one chosen for it, or none", () => {
    assert.equal(boardIllustration({ title: "Ops", illustration: "security" }), "security");
    assert.equal(boardIllustration({ title: "Ops", illustration: NO_ILLUSTRATION }), undefined);
  });

  it("is picked for a board nobody chose for, the same every time, from its address", () => {
    const board = { href: "/board/3f6c", title: "Ops" };
    const picked = boardIllustration(board);
    assert.ok(picked && (PICKED_ILLUSTRATIONS as readonly string[]).includes(picked));
    assert.equal(boardIllustration({ ...board, title: "Renamed" }), picked);
    assert.equal(boardIllustration({ ...board, illustration: "sunset" }), picked);
    const picks = new Set(["a", "b", "c", "d", "e", "f", "g", "h"].map((id) => boardIllustration({ href: `/board/${id}`, title: "" })));
    assert.ok(picks.size > 1);
  });
});
