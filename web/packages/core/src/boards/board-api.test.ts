import assert from "node:assert/strict";
import { describe, it } from "node:test";

import { ProblemError } from "../problem/problem.js";
import { BoardApi, detailsPatch, parseVersion } from "./board-api.js";

function recordingFetch(answer: (url: string, init: RequestInit) => Response) {
  const calls: { url: string; init: RequestInit }[] = [];
  const fetchStub = (async (url: string, init: RequestInit) => {
    calls.push({ url, init });
    return answer(url, init);
  }) as unknown as typeof fetch;
  return { fetchStub, calls };
}

describe("BoardApi", () => {
  it("sends a change with If-Match, its content type and the credentials' headers, and reads the new version", async () => {
    const { fetchStub, calls } = recordingFetch(() => new Response("{}", { status: 200, headers: { ETag: '"8"' } }));
    const api = new BoardApi({ baseUrl: "http://api", fetch: fetchStub, credentials: { headers: () => ({ "X-XSRF-TOKEN": "t" }) } });
    const answer = await api.change(
      { method: "PATCH", path: "/board/b1", contentType: "application/json-patch+json", body: detailsPatch({ title: "New" }) },
      7,
    );
    assert.equal(answer.version, 8);
    const call = calls[0]!;
    assert.equal(call.url, "http://api/board/b1");
    const headers = call.init.headers as Record<string, string>;
    assert.equal(headers["If-Match"], '"7"');
    assert.equal(headers["Content-Type"], "application/json-patch+json");
    assert.equal(headers["X-XSRF-TOKEN"], "t");
    assert.equal(call.init.body, JSON.stringify([{ op: "add", path: "/title", value: "New" }]));
  });

  it("reads every page of a list", async () => {
    const all = Array.from({ length: 130 }, (_, index) => ({ id: `b${index}` }));
    const { fetchStub, calls } = recordingFetch((url) => {
      const offset = Number(new URL(url).searchParams.get("offset"));
      return new Response(JSON.stringify(all.slice(offset, offset + 100)), { headers: { "X-Total-Count": "130" } });
    });
    const boards = await new BoardApi({ baseUrl: "http://api", fetch: fetchStub }).boards();
    assert.equal(boards.length, 130);
    assert.equal(calls.length, 2);
  });

  it("throws a ProblemError for an error response", async () => {
    const { fetchStub } = recordingFetch(
      () =>
        new Response(JSON.stringify({ type: "https://jayhamilton.github.io/armature/problems/not-permitted", title: "No", status: 403 }), {
          status: 403,
          headers: { "Content-Type": "application/problem+json" },
        }),
    );
    await assert.rejects(new BoardApi({ baseUrl: "", fetch: fetchStub }).board("b1"), (error: unknown) => {
      assert.ok(error instanceof ProblemError);
      return error.is("not-permitted");
    });
  });

  it("reads a strong ETag as a version, and anything else as none", () => {
    assert.equal(parseVersion('"12"'), 12);
    assert.equal(parseVersion('W/"12"'), undefined);
    assert.equal(parseVersion(null), undefined);
  });
});
