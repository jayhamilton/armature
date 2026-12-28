import { expect, test, type Browser, type Page } from '@playwright/test';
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

async function placeStatusMap(page: Page, server: FakeBoardServer, data: DataStub): Promise<void> {
  await createBoard(page, 'Incidents');
  await addGadget(page, 'Status map');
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
    data.value = { summary: '2 incidents are open.', incidents: [] };
    await data.serve(page);
    const app = new AppStub();
    app.trust = trust;
    await app.serve(page);

    await placeStatusMap(page, server, data);

    const gadget = page.getByTestId('mcp-app-gadget');
    await expect(gadget).toHaveAttribute('data-trust', trust);
    await expect(page.getByTestId('mcp-app-frame')).toHaveAttribute('sandbox', 'allow-scripts');
    const view = page.frameLocator('[data-testid="mcp-app-frame"]');
    await expect(view.locator('#summary')).toHaveText('2 incidents are open.');

    if (trust === 'untrusted') {
      await expect(view.locator('#report')).toHaveText('Refused');
      await expect(page.getByTestId('mcp-app-message')).toContainText('tools/call');
      expect(app.toolCalls).toEqual([]);
    } else {
      await expect(view.locator('#report')).toHaveText('Reported TT-9');
      await expect(page.getByTestId('mcp-app-message')).toHaveCount(0);
      expect(app.toolCalls).toEqual([{ name: 'report_incident', arguments: { area: 'North' } }]);
    }

    // New data reaches the view as a new tool result.
    data.value = { summary: 'No incidents are open.', incidents: [] };
    data.changed([...server.boards.values()].flatMap((copy) => copy.gadgets)[0]!.id);
    await expect(view.locator('#summary')).toHaveText('No incidents are open.');
  });
}

/** The view has reported once and the app was asked for one tool call. */
async function trustedAppOnBoard(browser: Browser) {
  const server = new FakeBoardServer();
  const page = await browserOn(browser, server, baseURL());
  const data = new DataStub();
  data.value = { summary: '2 incidents are open.', incidents: [] };
  await data.serve(page);
  const app = new AppStub();
  app.trust = 'trusted';
  await app.serve(page);
  await placeStatusMap(page, server, data);
  const view = page.frameLocator('[data-testid="mcp-app-frame"]');
  await expect(view.locator('#report')).toHaveText('Reported TT-9');
  return { server, page, app, view };
}

test('@sync a board refresh leaves a running app alone (INC-11g)', async ({ browser }) => {
  const { server, page, app, view } = await trustedAppOnBoard(browser);
  const callsBefore = app.toolCalls.length;
  // Only this loaded copy of the view carries the mark; a view loaded again would not.
  await view.locator('body').evaluate((body) => body.setAttribute('data-kept', 'yes'));

  // The board changes in another browser, then its gadget does; each redraws the board here.
  const [boardId, copy] = [...server.boards.entries()][0]!;
  server.changeElsewhere(boardId, 'Incidents today');
  await page.evaluate(() => window.dispatchEvent(new Event('focus')));
  await expect(page.getByRole('navigation')).toContainText('Incidents today');
  const gadget = copy.gadgets[0]!;
  server.changeGadgetElsewhere(gadget.id, { ...(gadget.properties as Record<string, never>), region: 'North' as never });
  await page.evaluate(() => window.dispatchEvent(new Event('focus')));
  await page.waitForTimeout(1000);

  await expect(view.locator('body')).toHaveAttribute('data-kept', 'yes');
  expect(app.toolCalls).toHaveLength(callsBefore);
});

test('@sync an app whose frame moved on the page answers again (INC-11g)', async ({ browser }) => {
  const { page, view } = await trustedAppOnBoard(browser);
  await view.locator('body').evaluate((body) => body.setAttribute('data-kept', 'yes'));

  // A browser loads an iframe again when it moves in the page, as when a gadget is dragged within its column.
  await page.getByTestId('mcp-app-frame').evaluate((frame) => frame.parentElement!.append(frame));

  await expect(view.locator('#summary')).toHaveText('2 incidents are open.');
  await expect(view.locator('body')).not.toHaveAttribute('data-kept', 'yes');
});

test('@sync picking up an app gadget does not run the app a second time (INC-12a)', async ({ browser }) => {
  const { page } = await trustedAppOnBoard(browser);
  const heading = page.getByText('Status map', { exact: true }).first();
  await heading.hover();
  const at = (await heading.boundingBox())!;
  await page.mouse.down();
  await page.mouse.move(at.x + 30, at.y + 40, { steps: 5 });
  const ghost = page.getByTestId('gadget-ghost');
  await expect(ghost).toContainText('Status map');
  await expect(ghost.locator('iframe')).toHaveCount(0);
  await page.mouse.up();
});
