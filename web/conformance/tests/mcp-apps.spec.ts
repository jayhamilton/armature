import { expect, test, type Page } from '@playwright/test';
import { AppStub } from '../support/app-stub';
import { browserOn, FakeBoardServer } from '../support/board-server-stub';
import { DataStub } from '../support/data-stub';
import { addGadget, createBoard } from '../support/host';

/**
 * INC-07d: a gadget drawn by a capability's own MCP App. Every host shows the view in a sandboxed frame, sends it
 * the gadget's data as its tool result, and holds it to its trust level (ADR-0030): an untrusted app's tool call is
 * refused before it leaves the browser, and a trusted app's goes to the server through `arm:app-tool`.
 */

const baseURL = () => test.info().project.use.baseURL!;

async function placeOutageMap(page: Page, server: FakeBoardServer, data: DataStub): Promise<void> {
  await createBoard(page, 'Outages');
  await addGadget(page, 'Outage map');
  await expect.poll(() => [...server.boards.values()].flatMap((copy) => copy.gadgets).length).toBe(1);
  const gadget = [...server.boards.values()].flatMap((copy) => copy.gadgets)[0]!;
  data.links = AppStub.appLink(gadget.id);
  server.changeGadgetElsewhere(gadget.id, gadget.properties as Record<string, never>);
  await page.evaluate(() => window.dispatchEvent(new Event('focus')));
  data.changed(gadget.id);
}

for (const trust of ['untrusted', 'trusted'] as const) {
  test(`@sync an MCP App gadget draws its view and is held to its trust level (${trust})`, async ({ browser }) => {
    const server = new FakeBoardServer();
    const page = await browserOn(browser, server, baseURL());
    const data = new DataStub();
    data.value = { summary: '2 outages are open.', outages: [] };
    await data.serve(page);
    const app = new AppStub();
    app.trust = trust;
    await app.serve(page);

    await placeOutageMap(page, server, data);

    const gadget = page.getByTestId('mcp-app-gadget');
    await expect(gadget).toHaveAttribute('data-trust', trust);
    await expect(page.getByTestId('mcp-app-frame')).toHaveAttribute('sandbox', 'allow-scripts');
    const view = page.frameLocator('[data-testid="mcp-app-frame"]');
    await expect(view.locator('#summary')).toHaveText('2 outages are open.');

    if (trust === 'untrusted') {
      await expect(view.locator('#report')).toHaveText('Refused');
      await expect(page.getByTestId('mcp-app-message')).toContainText('tools/call');
      expect(app.toolCalls).toEqual([]);
    } else {
      await expect(view.locator('#report')).toHaveText('Reported TT-9');
      await expect(page.getByTestId('mcp-app-message')).toHaveCount(0);
      expect(app.toolCalls).toEqual([{ name: 'report_outage', arguments: { area: 'North' } }]);
    }

    // New data reaches the view as a new tool result.
    data.value = { summary: 'No outages are open.', outages: [] };
    data.changed([...server.boards.values()].flatMap((copy) => copy.gadgets)[0]!.id);
    await expect(view.locator('#summary')).toHaveText('No outages are open.');
  });
}
