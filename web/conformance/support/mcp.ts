import type { Page } from '@playwright/test';

/** An open MCP connection to Armature as a signed in person, over SSE, as an AI app holds one. */
export interface McpSession {
  /** Sends one request and waits for its result. */
  request(method: string, params?: Record<string, unknown>): Promise<any>;
  close(): void;
}

/**
 * Connects to Armature's MCP server as an AI app does: a device code the person signed in on this page's browser
 * approves, then the MCP handshake over SSE.
 */
export async function mcpSession(page: Page, backend: string): Promise<McpSession> {
  const form = (path: string, fields: Record<string, string>) => fetch(backend + path, { method: 'POST', body: new URLSearchParams(fields) }).then((answer) => answer.json());
  const device = await form('/oauth2/device_authorization', { client_id: 'armature-cli', scope: 'profile' });
  const approval = await page.context().newPage();
  await approval.goto(device.verification_uri_complete);
  // The first time, the person is asked to allow it; after that the address alone approves.
  const allow = approval.locator('button[type=submit], input[type=submit]').first();
  if (await allow.isVisible()) {
    for (const scope of await approval.locator('input[type=checkbox]').all()) await scope.check();
    await allow.click();
    // Armature's own page after the approval (SignInPageController.DEVICE_DONE, since PR 117).
    await approval.waitForURL(/device-signed-in/);
  }
  await approval.close();
  const { access_token: token } = await form('/oauth2/token', {
    grant_type: 'urn:ietf:params:oauth:grant-type:device_code', client_id: 'armature-cli', device_code: device.device_code,
  });
  if (!token) throw new Error('The device code was not approved');

  const headers = { Authorization: `Bearer ${token}` };
  const closing = new AbortController();
  const stream = await fetch(`${backend}/sse`, { headers: { ...headers, Accept: 'text/event-stream' }, signal: closing.signal });
  const events = messages(stream.body!);
  const endpoint = (await events.next()).value as string;
  const send = (message: object) => fetch(new URL(endpoint, backend), {
    method: 'POST', headers: { ...headers, 'Content-Type': 'application/json' }, body: JSON.stringify({ jsonrpc: '2.0', ...message }),
  });
  const answerTo = async (id: number) => {
    // Not a `for await`: leaving one closes the stream, and the next answer comes on it too.
    for (let next = await events.next(); !next.done; next = await events.next()) {
      const message = JSON.parse(next.value);
      if (message.id === id) {
        if (message.error) throw new Error(`MCP error ${message.error.code}: ${message.error.message}`);
        return message.result;
      }
    }
    throw new Error(`The MCP stream ended before answer ${id}`);
  };
  let nextId = 1;
  const request = async (method: string, params: Record<string, unknown> = {}) => {
    const id = nextId++;
    await send({ id, method, params });
    return answerTo(id);
  };
  try {
    await request('initialize', { protocolVersion: '2024-11-05', capabilities: {}, clientInfo: { name: 'guide', version: '1' } });
    await send({ method: 'notifications/initialized' });
  } catch (failed) {
    closing.abort();
    throw failed;
  }
  return { request, close: () => closing.abort() };
}

/**
 * Calls one of Armature's own tools over MCP, as an AI app does (see mcpSession), and reads the JSON its text holds.
 * It stands in for the model, so what the tool makes is real.
 */
export async function callTool(page: Page, backend: string, name: string, args: Record<string, unknown>): Promise<Record<string, unknown>> {
  const session = await mcpSession(page, backend);
  try {
    const text = (await session.request('tools/call', { name, arguments: args })).content[0].text as string;
    const parsed = JSON.parse(text);
    return typeof parsed === 'string' ? JSON.parse(parsed) : parsed;
  } finally {
    session.close();
  }
}

/** The data of each server sent event, in order. */
async function* messages(body: ReadableStream<Uint8Array>): AsyncGenerator<string> {
  const decoder = new TextDecoder();
  let rest = '';
  for await (const chunk of body as unknown as AsyncIterable<Uint8Array>) {
    rest += decoder.decode(chunk, { stream: true });
    const blocks = rest.split(/\r?\n\r?\n/);
    rest = blocks.pop()!;
    for (const block of blocks) {
      const data = block.split(/\r?\n/).filter((line) => line.startsWith('data:')).map((line) => line.slice(5).trimStart()).join('\n');
      if (data) yield data;
    }
  }
}
