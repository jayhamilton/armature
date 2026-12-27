import assert from "node:assert/strict";
import { after, before, test } from "node:test";

import { Client } from "@modelcontextprotocol/sdk/client/index.js";
import { StreamableHTTPClientTransport } from "@modelcontextprotocol/sdk/client/streamableHttp.js";

import { httpServer } from "./server.mjs";

const client = new Client({ name: "test", version: "1.0.0" });

before(async () => {
  await new Promise((ready) => httpServer.listen(0, "127.0.0.1", ready));
  await client.connect(new StreamableHTTPClientTransport(new URL(`http://127.0.0.1:${httpServer.address().port}/mcp`)));
});

after(async () => {
  await client.close();
  httpServer.closeAllConnections();
  httpServer.close();
});

test("every tool says what it does and that it only reads", async () => {
  const { tools } = await client.listTools();
  assert.deepEqual(tools.map((tool) => tool.name), ["list_offices"]);
  for (const tool of tools) {
    assert.ok(tool.description);
    assert.equal(tool.annotations?.readOnlyHint, true);
  }
});

test("the tool answers with structured data", async () => {
  const all = await client.callTool({ name: "list_offices", arguments: {} });
  assert.equal(all.structuredContent.offices.length, 2);
  const one = await client.callTool({ name: "list_offices", arguments: { office: "warehouse" } });
  assert.deepEqual(one.structuredContent.offices.map((each) => each.status), ["Too warm"]);
});
