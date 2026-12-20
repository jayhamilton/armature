import assert from "node:assert/strict";
import { describe, it } from "node:test";

import { presentProblem } from "./present-problem.js";
import { PROBLEM_TYPE_BASE, ProblemError, readProblem, type Problem } from "./problem.js";

const conflict: Problem = {
  type: PROBLEM_TYPE_BASE + "board-version-conflict",
  title: "The board changed since you last read it",
  status: 412,
  detail: "Board 'b1' is at version 5.",
  code: "ARM-BOARD-412-VERSION-CONFLICT",
  _links: { help: { href: "/help/problems/board-version-conflict" }, current: { href: "/board/b1" } },
};

describe("readProblem", () => {
  it("reads an RFC 9457 problem", async () => {
    const response = new Response(JSON.stringify(conflict), {
      status: 412,
      headers: { "Content-Type": "application/problem+json" },
    });
    const problem = await readProblem(response);
    assert.deepEqual(problem, conflict);
    assert.ok(new ProblemError(problem).is("board-version-conflict"));
  });

  it("turns any other error response into an internal-error shaped problem with its status", async () => {
    const problem = await readProblem(new Response("<html>Bad gateway</html>", { status: 502, statusText: "Bad Gateway" }));
    assert.equal(problem.status, 502);
    assert.equal(problem.type, PROBLEM_TYPE_BASE + "internal-error");
    assert.match(problem.detail ?? "", /502 Bad Gateway/);
  });
});

describe("presentProblem", () => {
  it("offers the problem's links as actions, the remedy first and help last", () => {
    const presented = presentProblem(conflict);
    assert.equal(presented.title, conflict.title);
    assert.equal(presented.code, conflict.code);
    assert.deepEqual(
      presented.actions.map((action) => [action.relation, action.label, action.href]),
      [
        ["current", "Load the current version", "/board/b1"],
        ["help", "Read about this", "/help/problems/board-version-conflict"],
      ],
    );
  });

  it("keeps field errors, and offers a link it has no label for under its own name", () => {
    const presented = presentProblem({
      type: PROBLEM_TYPE_BASE + "invalid-request",
      title: "The request is not valid",
      status: 400,
      errors: [{ pointer: "/title", detail: "a board needs a title." }],
      _links: { retry: { href: "/board" } },
    });
    assert.deepEqual(presented.fieldErrors, [{ pointer: "/title", detail: "a board needs a title." }]);
    assert.deepEqual(presented.actions, [{ relation: "retry", label: "retry", href: "/board" }]);
    assert.equal(presented.detail, undefined);
  });
});
