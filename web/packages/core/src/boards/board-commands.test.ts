import assert from "node:assert/strict";
import { describe, it } from "node:test";
import type { BoardAction } from "./board-actions.js";
import { boardCommands, boardStateName } from "./board-commands.js";
import type { HostEditingView } from "./host-board-editing.js";

function shown(state: HostEditingView["state"], paused: boolean, ...actions: BoardAction[]) {
  const { main, more } = boardCommands({ state, paused, actions: new Set(actions) });
  return [main?.name, ...more.map((command) => command.name)];
}

describe("the board bar's commands (INC-11c)", () => {
  it("makes the next step the main button and lists the rest", () => {
    assert.deepEqual(shown("open", false, "configure", "publish", "discard"), ["publish", "pause", "discard"]);
    assert.deepEqual(shown("open", false, "configure", "lock", "archive"), [undefined, "pause", "lock", "archive"]);
  });

  it("offers only what the board's links do", () => {
    assert.deepEqual(shown("open", false, "configure"), [undefined, "pause"]);
  });

  it("offers sharing after pausing and before what ends a board, when the links offer it (SPEC-SHARE-01)", () => {
    assert.deepEqual(shown("open", false, "configure", "publish", "discard", "share"), ["publish", "pause", "share", "discard"]);
    assert.deepEqual(shown("readOnly", false, "unlock", "share"), ["unlock", "share"]);
    assert.deepEqual(shown("open", false, "configure", "publish"), ["publish", "pause"]);
  });

  it("keeps the way back from pausing in sight, and the transitions in the menu", () => {
    assert.deepEqual(shown("guarded", true, "configure", "publish"), ["resume", "publish"]);
  });

  it("asks first, naming the board, only for what cannot be undone (INC-11d)", () => {
    const { main, more } = boardCommands({
      state: "open",
      paused: false,
      actions: new Set<BoardAction>(["publish", "lock", "unlock", "archive", "discard"]),
    });
    const asking = [main!, ...more].filter((command) => command.confirm);
    assert.deepEqual(asking.map((command) => command.name), ["archive", "discard"]);
    for (const command of asking) assert.match(command.confirm!("Sales").message, /"Sales".*cannot be undone/);
  });

  it("names a state it does not know as the server does", () => {
    assert.equal(boardStateName("LOCKED"), "Locked");
    assert.equal(boardStateName("FROZEN"), "FROZEN");
  });
});
