import assert from "node:assert/strict";
import { readFileSync, writeFileSync } from "node:fs";
import { describe, it } from "node:test";

import { machineDiagram } from "../boards/machine-diagram.test-support.js";
import { createAssistantRunMachine, startAssistantRun, type AssistantRunView } from "./assistant-run-machine.js";

/** Run from web/packages/core; WRITE_DIAGRAMS=1 rewrites the file, then docs/architecture/render.sh draws it. */
const DIAGRAM = "../../../docs/architecture/state/assistant-run.puml";

describe("the assistant run machine", () => {
  it("is busy until the first word, and says when the model is thinking", () => {
    const run = startAssistantRun();
    const views: AssistantRunView[] = [];
    run.subscribe((view) => views.push(view));

    run.send();
    run.receive({ type: "RUN_STARTED", threadId: "t", runId: "r" });
    run.receive({ type: "TOOL_CALL_START", toolCallId: "1", toolCallName: "navigate_boards" });
    run.receive({ type: "TEXT_MESSAGE_START", messageId: "m" });
    run.receive({ type: "RUN_FINISHED", threadId: "t", runId: "r" });

    assert.deepEqual(views.map((view) => view.state), ["idle", "waiting", "thinking", "replying", "idle"]);
    assert.deepEqual(views.map((view) => view.busy), [false, true, true, false, false]);
    assert.deepEqual(views.map((view) => view.thinking), [false, false, true, false, false]);
    run.stop();
  });

  it("fails on an error or a lost request, and the next message starts over", () => {
    const run = startAssistantRun();
    let last: AssistantRunView | undefined;
    run.subscribe((view) => (last = view));
    run.send();
    run.receive({ type: "RUN_ERROR", message: "boom" });
    assert.equal(last?.state, "failed");
    run.send();
    run.fail();
    assert.equal(last?.state, "failed");
    assert.deepEqual(run.view(), last);
    run.stop();
  });

  it("matches its diagram", () => {
    const generated = machineDiagram(
      createAssistantRunMachine(),
      "assistant-run",
      "Assistant run (core, INC-03d)",
      "One chat turn; STARTED, TEXT, FINISHED, and FAILED come from the turn's AG-UI events.",
    );
    if (process.env["WRITE_DIAGRAMS"] === "1") {
      writeFileSync(DIAGRAM, generated);
    }
    assert.equal(readFileSync(DIAGRAM, "utf8"), generated, "run with WRITE_DIAGRAMS=1, then render.sh");
  });
});
