import { expect, test } from '@playwright/test';
import { browserOn, FakeBoardServer } from '../support/board-server-stub';
import { DataStub } from '../support/data-stub';
import { addGadget, createBoard } from '../support/host';

/**
 * INC-04e: a built in gadget is drawn by its element from @armature/elements in every host, reads its
 * data source's value through its `arm:data` link, and reads it again when the board's event stream says
 * it changed. The data link and the stream are stubbed here; the backend's side is tested in
 * GadgetDataApiTest and EventStreamTest.
 */

const baseURL = () => test.info().project.use.baseURL!;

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
