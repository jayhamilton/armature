import assert from "node:assert/strict";
import { describe, it } from "node:test";
import { explainProblemPrompt } from "./explain-problem.js";

describe("asking the assistant about a problem", () => {
  it("passes on what the person saw, with the type and code the help search needs", () => {
    const prompt = explainProblemPrompt(
      {
        type: "https://jayhamilton.github.io/armature/problems/board-version-conflict",
        title: "The board changed",
        status: 412,
        detail: "Someone else saved this board first.",
        code: "ARM-BOARD-412-VERSION-CONFLICT",
      },
      '"Sales"',
    );
    assert.equal(
      prompt,
      [
        'I got this problem with "Sales": The board changed.',
        "Someone else saved this board first.",
        "Its type is https://jayhamilton.github.io/armature/problems/board-version-conflict and its code is ARM-BOARD-412-VERSION-CONFLICT.",
        "What does it mean, and what can I do about it?",
      ].join("\n"),
    );
  });

  it("leaves out what the problem does not have", () => {
    assert.equal(
      explainProblemPrompt({ type: "about:blank", title: "Not found", status: 404 }),
      "I got this problem: Not found.\nIts type is about:blank.\nWhat does it mean, and what can I do about it?",
    );
  });
});
