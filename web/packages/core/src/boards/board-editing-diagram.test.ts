import assert from "node:assert/strict";
import { readFileSync, writeFileSync } from "node:fs";
import { describe, it } from "node:test";

import { createBoardEditingMachine } from "./board-editing-machine.js";
import { machineDiagram } from "./machine-diagram.test-support.js";

/** Run from web/packages/core; WRITE_DIAGRAMS=1 rewrites the file, then docs/architecture/render.sh draws it. */
const DIAGRAM = "../../../docs/architecture/state/board-editing.puml";

describe("the board editing diagram", () => {
  it("matches the machine", () => {
    const generated = machineDiagram(
      createBoardEditingMachine(new Set()),
      "board-editing",
      "Board editing (core, INC-02c1)",
      "States follow the actions a board's links offer; GUARD and UNGUARD are remembered in every state."
    );
    if (process.env["WRITE_DIAGRAMS"] === "1") {
      writeFileSync(DIAGRAM, generated);
    }
    assert.equal(readFileSync(DIAGRAM, "utf8"), generated, "run with WRITE_DIAGRAMS=1, then render.sh");
  });
});
