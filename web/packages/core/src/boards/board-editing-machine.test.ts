import assert from "node:assert/strict";
import { describe, it } from "node:test";

import type { BoardAction } from "./board-actions.js";
import { startBoardEditing } from "./board-editing-machine.js";

const set = (...actions: BoardAction[]) => new Set<BoardAction>(actions);

/** The board editing machine (SPEC-INC-02, 02c1 scope 4). */
describe("board editing machine", () => {
  it("is open when the links offer configure, and read only when they do not", () => {
    const editing = startBoardEditing(set("configure", "remove", "lock"));
    assert.deepEqual([editing.view().state, editing.view().canChange], ["open", true]);
    editing.send({ type: "ACTIONS", actions: set("remove", "unlock") });
    assert.deepEqual([editing.view().state, editing.view().canChange], ["readOnly", false]);
    assert.ok(editing.view().actions.has("unlock"));
  });

  it("guards an editable board on this screen only, and remembers the guard while it is read only", () => {
    const editing = startBoardEditing(set("configure"));
    editing.send({ type: "GUARD" });
    assert.deepEqual([editing.view().state, editing.view().canChange], ["guarded", false]);
    editing.send({ type: "ACTIONS", actions: set("unlock") });
    assert.equal(editing.view().state, "readOnly");
    editing.send({ type: "ACTIONS", actions: set("configure", "lock") });
    assert.equal(editing.view().state, "guarded");
    editing.send({ type: "UNGUARD" });
    assert.equal(editing.view().state, "open");
  });

  it("waits for the server's answer after a transition, and gives up on a failure", () => {
    const editing = startBoardEditing(set("configure", "lock"));
    const seen: string[] = [];
    const stop = editing.subscribe((view) => seen.push(view.state));
    editing.send({ type: "TRANSITION" });
    editing.send({ type: "ACTIONS", actions: set() });
    assert.equal(editing.view().state, "transitioning");
    editing.send({ type: "ACTIONS", actions: set("remove", "unlock") });
    assert.equal(editing.view().state, "readOnly");
    stop();
    assert.deepEqual(seen, ["open", "transitioning", "readOnly"]);

    editing.send({ type: "TRANSITION" });
    editing.send({ type: "FAILED" });
    assert.equal(editing.view().state, "readOnly");
    editing.stop();
  });
});
