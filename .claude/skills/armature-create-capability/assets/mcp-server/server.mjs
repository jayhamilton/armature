/**
 * A small MCP server to start a capability from. Copy this folder, rename the server, and replace the tool.
 *
 * Armature reads the name, version, and tools from here when the capability is registered, so say in each description
 * what a person would ask. A tool without `readOnlyHint: true` is offered to the assistant only if the capability is
 * trusted. Each request gets its own server and transport, so nothing is kept between calls.
 */
import { createServer } from "node:http";
import { pathToFileURL } from "node:url";

import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import { StreamableHTTPServerTransport } from "@modelcontextprotocol/sdk/server/streamableHttp.js";
import { z } from "zod";

/** Stands in for your service: replace it with a call to the real one. */
const OFFICES = [
  { office: "Main office", temperature: 21, status: "Normal" },
  { office: "Warehouse", temperature: 27, status: "Too warm" },
];

function sampleServer() {
  const server = new McpServer({ name: "office-climate", title: "Office climate", version: "1.0.0" });
  server.registerTool(
    "list_offices",
    {
      title: "Office temperatures",
      description: "Lists each office with its temperature now, in degrees Celsius, and whether that is normal.",
      inputSchema: { office: z.string().optional().describe("Only this office; leave out for all of them.") },
      outputSchema: {
        offices: z.array(z.object({ office: z.string(), temperature: z.number(), status: z.string() })),
      },
      annotations: { readOnlyHint: true },
    },
    async ({ office }) => {
      const offices = OFFICES.filter((each) => !office || each.office.toLowerCase() === office.toLowerCase());
      return { content: [{ type: "text", text: `${offices.length} offices.` }], structuredContent: { offices } };
    },
  );
  return server;
}

export const httpServer = createServer(async (request, response) => {
  if (request.url !== "/mcp") {
    response.writeHead(404).end();
    return;
  }
  if (request.method !== "POST") {
    response.writeHead(405, { Allow: "POST" }).end();
    return;
  }
  const server = sampleServer();
  const transport = new StreamableHTTPServerTransport({ sessionIdGenerator: undefined, enableJsonResponse: true });
  response.on("close", () => void server.close());
  try {
    await server.connect(transport);
    await transport.handleRequest(request, response);
  } catch (failure) {
    console.error(failure);
    if (!response.headersSent) {
      response.writeHead(500).end();
    }
  }
});

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const port = Number(process.env.PORT ?? 8765);
  // This computer only, and by number: Node and Java can disagree on which address localhost is.
  httpServer.listen(port, "127.0.0.1", () => console.log(`MCP server at http://127.0.0.1:${port}/mcp`));
}
