import { expect, test, type Page, type Route } from '@playwright/test';
import { browserOn, FakeBoardServer } from '../support/board-server-stub';
import { addGadget, createBoard } from '../support/host';

/**
 * INC-04e: a built in gadget is drawn by its element from @armature/elements in every host, reads its
 * data source's value through its `arm:data` link, and reads it again when the board's event stream says
 * it changed. The data link and the stream are stubbed here; the backend's side is tested in
 * GadgetDataApiTest and EventStreamTest.
 */

const baseURL = () => test.info().project.use.baseURL!;

/** The stand in for `/gadgetInstance/{id}/data` and `/eventStream`: a value, and events to send. */
class DataStub {
  value: unknown = [{ service: 'Fiber', health: 'Good' }];
  private pending: string[] = [];
  private nextId = 1;
  readonly reads: string[] = [];

  /** Tells the board that the gadget's data changed, on its next stream connection. */
  changed(gadgetId: string): void {
    this.pending.push(
      `id: ${this.nextId++}\nevent: gadget.data.changed\ndata: ${JSON.stringify({
        gadgetInstance: { id: gadgetId, href: `/gadgetInstance/${gadgetId}` },
        _links: { data: { href: `/gadgetInstance/${gadgetId}/data` } },
      })}\n\n`
    );
  }

  async serve(page: Page): Promise<void> {
    await page.context().route(/\/gadgetInstance\/[^/]+\/data$/, (route: Route) => {
      this.reads.push(route.request().url());
      return route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ '@type': 'GadgetData', dataSource: { '@type': 'RestSource', updateMode: 'push' }, value: this.value }),
      });
    });
    // Each answer ends the stream; `retry` brings the browser back at once, the way a long stream would
    // deliver the next event.
    await page.context().route(/\/eventStream\?/, (route: Route) => {
      const events = this.pending.splice(0).join('');
      return route.fulfill({ status: 200, contentType: 'text/event-stream', body: `retry: 200\n\n${events}` });
    });
  }
}

test('@sync a gadget bound to a data source shows its value and follows a change', async ({ browser }) => {
  const server = new FakeBoardServer();
  const page = await browserOn(browser, server, baseURL());
  const data = new DataStub();
  await data.serve(page);

  await createBoard(page, 'Live data');
  await addGadget(page, 'Table');
  await expect(page.getByRole('cell', { name: 'Line A' })).toBeVisible();

  // The gadget gets a data source on the server, as the demo board's gadgets have one.
  await expect.poll(() => [...server.boards.values()].flatMap((copy) => copy.gadgets).length).toBe(1);
  const gadget = [...server.boards.values()].flatMap((copy) => copy.gadgets)[0]!;
  server.changeGadgetElsewhere(gadget.id, {
    ...(gadget.properties as Record<string, never>),
    dataSource: { '@type': 'RestSource', endpoint: { id: 'demo-fiber' }, updateMode: 'push' },
  });
  await page.evaluate(() => window.dispatchEvent(new Event('focus')));

  await expect(page.getByRole('cell', { name: 'Good' })).toBeVisible();
  await expect(page.getByRole('cell', { name: 'Line A' })).toHaveCount(0);

  data.value = [{ service: 'Fiber', health: 'Down' }];
  data.changed(gadget.id);
  await expect(page.getByRole('cell', { name: 'Down' })).toBeVisible();
  expect(data.reads.length).toBeGreaterThanOrEqual(2);
});
