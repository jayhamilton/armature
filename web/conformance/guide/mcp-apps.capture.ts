import { mkdirSync } from 'node:fs';
import { expect, test } from '@playwright/test';
import { mcpSession } from '../support/mcp';
import { BACKEND, REPO, picturePage, pictureAt, signedIn } from './support';

/**
 * The picture for "Show Armature in Claude or ChatGPT" (docs/help/tasks). Claude and ChatGPT cannot be driven from
 * here, so the frame around the chart is an illustration of an AI app's conversation, and says so. Everything inside
 * the frame is real: the tool list names the chart's view, the view is the `ui://armature/charts.html` resource the
 * backend serves, the chart is drawn from what `present_chart` answered, and the view gets it through the MCP Apps
 * handshake (`ui/initialize`, then the tool's input and result), as Claude or ChatGPT would send them.
 */
const IMAGES = `${REPO}/docs/help/images`;
const CHART = {
  chartType: 'bar',
  title: 'Open tickets by region',
  labels: ['North', 'South', 'East', 'West'],
  series: [{ name: 'Open tickets', values: [12, 7, 9, 4] }],
};
const QUESTION = 'Use Armature to chart open tickets by region as a bar chart: North 12, South 7, East 9, West 4.';

/** A plain conversation, in no product's look, with the view in a sandboxed frame and a small MCP Apps host. */
const CONVERSATION = `<!DOCTYPE html><html><head><meta charset="utf-8"><style>
  :root { color-scheme: dark; }
  body { margin: 0; background: #121416; color: #eceeee; font: 15px/1.5 system-ui, sans-serif; }
  .label { background: #2a2e30; color: #cfd4d6; font-size: 13px; padding: 8px 24px; text-align: center; }
  main { max-width: 760px; margin: 0 auto; padding: 28px 24px; }
  .you { margin-left: auto; max-width: 70%; background: #222627; border-radius: 16px; padding: 10px 16px; width: fit-content; }
  .reply { margin: 20px 0 10px; color: #cfd4d6; }
  .tool { font-size: 12px; color: #9aa1a4; margin: 0 0 6px; }
  iframe { display: block; width: 100%; height: 360px; border: 1px solid #2a2e30; border-radius: 12px; background: #191c1d; }
</style></head><body>
<div class="label">Illustration: how an AI app that shows MCP Apps, such as Claude Desktop, draws Armature's chart.
The chart inside the frame is Armature's real view.</div>
<main>
  <p class="you">${QUESTION}</p>
  <p class="reply">Here is the chart of open tickets by region. North has the most, with 12.</p>
  <p class="tool">Armature · present_chart</p>
  <iframe id="view" sandbox="allow-scripts" title="Armature's chart"></iframe>
</main>
<script>
  // The host's side of the MCP Apps handshake (SEP-1865), as small as it can be: answer ui/initialize, then send the
  // tool's input and result once the view says it is initialized, and follow the view's height.
  const frame = document.getElementById('view');
  const post = (message) => frame.contentWindow.postMessage({ jsonrpc: '2.0', ...message }, '*');
  window.addEventListener('message', (event) => {
    if (event.source !== frame.contentWindow) return;
    const message = event.data;
    if (!message || message.jsonrpc !== '2.0') return;
    if (message.method === 'ui/initialize') {
      post({ id: message.id, result: {
        protocolVersion: message.params.protocolVersion,
        hostInfo: { name: 'Illustration', version: '1.0.0' },
        hostCapabilities: {},
        hostContext: { theme: 'dark', displayMode: 'inline' },
      } });
    } else if (message.method === 'ui/notifications/initialized') {
      post({ method: 'ui/notifications/tool-input', params: { arguments: window.toolInput } });
      post({ method: 'ui/notifications/tool-result', params: window.toolResult });
    } else if (message.method === 'ui/notifications/size-changed') {
      if (message.params && message.params.height) frame.style.height = message.params.height + 'px';
    } else if (message.id !== undefined) {
      post({ id: message.id, result: {} });
    }
  });
</script></body></html>`;

test('a chart from Armature in an AI app', async ({ browser }) => {
  mkdirSync(IMAGES, { recursive: true });
  const alice = await signedIn(browser, 'alice@example.com');
  const session = await mcpSession(alice, BACKEND);
  let view = '';
  let result: unknown = null;
  try {
    // What an AI app learns from the tool list: present_chart is drawn by this view.
    const { tools } = await session.request('tools/list');
    const chart = tools.find((tool: { name: string }) => tool.name === 'present_chart');
    expect(chart._meta.ui.resourceUri).toBe('ui://armature/charts.html');
    const { contents } = await session.request('resources/read', { uri: chart._meta.ui.resourceUri });
    expect(contents[0].mimeType).toBe('text/html;profile=mcp-app');
    view = contents[0].text;
    result = await session.request('tools/call', { name: 'present_chart', arguments: CHART });
  } finally {
    session.close();
  }
  await alice.context().close();

  const page = await picturePage(browser, { viewport: { width: 1100, height: 720 } });
  await page.setContent(CONVERSATION);
  await page.evaluate(({ html, input, answer }) => {
    Object.assign(window, { toolInput: input, toolResult: answer });
    (document.getElementById('view') as HTMLIFrameElement).srcdoc = html;
  }, { html: view, input: CHART, answer: result });
  await expect(page.frameLocator('#view').locator('#chart-title')).toHaveText(CHART.title, { timeout: 20_000 });
  await pictureAt(page, `${IMAGES}/armature-chart-in-an-ai-app.png`);
  await page.context().close();
});
