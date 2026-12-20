import assert from "node:assert/strict";
import { describe, it } from "node:test";

import { PROBLEM_TYPE_BASE } from "../problem/problem.js";
import { connectTo, sessionCredentials } from "./backend-session.js";

function answering(response: Response | Error): typeof fetch {
  return (async () => {
    if (response instanceof Error) throw response;
    return response;
  }) as unknown as typeof fetch;
}

describe("connectTo", () => {
  it("is signed in when the board resources answer", async () => {
    assert.equal(await connectTo("", answering(new Response("[]", { status: 200 }))), "signed-in");
  });

  it("is signed out only on Armature's authentication-required problem", async () => {
    const problem = { type: PROBLEM_TYPE_BASE + "authentication-required", title: "Sign in", status: 401 };
    const response = new Response(JSON.stringify(problem), { status: 401, headers: { "Content-Type": "application/problem+json" } });
    assert.equal(await connectTo("", answering(response)), "signed-out");
  });

  it("is standalone when nothing answers for boards, and offline when the network is down", async () => {
    assert.equal(await connectTo("", answering(new Response("proxy error", { status: 500 }))), "standalone");
    assert.equal(await connectTo("", answering(new Response("<html>", { status: 404 }))), "standalone");
    assert.equal(await connectTo("", answering(new TypeError("fetch failed"))), "offline");
  });
});

describe("sessionCredentials", () => {
  it("sends the CSRF cookie's token on changes only", () => {
    const credentials = sessionCredentials(() => "theme=dark; XSRF-TOKEN=a%2Bb; other=1");
    assert.deepEqual(credentials.headers("PATCH"), { "X-XSRF-TOKEN": "a+b" });
    assert.deepEqual(credentials.headers("GET"), {});
    assert.deepEqual(sessionCredentials(() => "").headers("POST"), {});
  });
});
