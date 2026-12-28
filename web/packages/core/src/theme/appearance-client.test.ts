import assert from "node:assert/strict";
import { describe, it } from "node:test";
import { AppearanceClient, reconcileAppearance } from "./appearance-client.js";

/** A backend that keeps one person's appearance, and records what it was asked. */
function backend(saved?: string) {
  const calls: { method: string; url: string; body?: string; headers: Record<string, string> }[] = [];
  let theme = saved;
  const fetch = (async (url: string, init: RequestInit) => {
    calls.push({ method: init.method ?? "GET", url, body: init.body as string | undefined, headers: init.headers as Record<string, string> });
    if (init.method === "PUT") theme = (JSON.parse(init.body as string) as { theme: string }).theme;
    const body = { id: "me", href: "/appearance/me", "@type": "Appearance", themes: ["armature-dark", "cosmic"], ...(theme ? { theme } : {}) };
    return new Response(JSON.stringify(body), { status: 200, headers: { "Content-Type": "application/json" } });
  }) as typeof globalThis.fetch;
  const client = new AppearanceClient({ baseUrl: "http://armature.test", headers: (method): Record<string, string> => (method === "GET" ? {} : { "X-XSRF-TOKEN": "t" }), fetch });
  return { client, calls };
}

describe("AppearanceClient", () => {
  it("reads and sets /appearance/me, with the session's token on a change", async () => {
    const { client, calls } = backend();
    assert.equal((await client.read()).theme, undefined);
    assert.equal((await client.save("cosmic")).theme, "cosmic");
    assert.deepEqual(calls.map((call) => `${call.method} ${call.url}`), ["GET http://armature.test/appearance/me", "PUT http://armature.test/appearance/me"]);
    assert.equal(calls[1]?.body, '{"theme":"cosmic"}');
    assert.equal(calls[1]?.headers["X-XSRF-TOKEN"], "t");
  });
});

describe("reconcileAppearance", () => {
  it("shows the person's saved theme, whatever the browser had", async () => {
    const { client, calls } = backend("cosmic");
    assert.equal(await reconcileAppearance(client, "corporate"), "cosmic");
    assert.equal(calls.length, 1);
  });

  it("saves the browser's choice for a person who has none saved, and keeps it on screen", async () => {
    const { client, calls } = backend();
    assert.equal(await reconcileAppearance(client, "corporate"), undefined);
    assert.equal(calls[1]?.body, '{"theme":"corporate"}');
  });

  it("saves nothing for a browser that never chose, and keeps the browser's theme when the backend fails", async () => {
    const { client, calls } = backend();
    assert.equal(await reconcileAppearance(client, undefined), undefined);
    assert.equal(calls.length, 1);
    const failing = new AppearanceClient({ baseUrl: "", fetch: (async () => { throw new TypeError("offline"); }) as typeof globalThis.fetch });
    assert.equal(await reconcileAppearance(failing, "cosmic"), undefined);
  });
});
