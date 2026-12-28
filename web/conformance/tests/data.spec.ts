import { expect, test } from '@playwright/test';
import { browserOn, FakeBoardServer } from '../support/board-server-stub';
import { stubBackend } from '../support/backend-stub';
import { DataStub } from '../support/data-stub';
import { addGadget, configureGadget, createBoard, saveConfiguration } from '../support/host';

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
    dataSource: { '@type': 'RestSource', endpoint: { id: 'demo-hosting' }, updateMode: 'push' },
  });
  await page.evaluate(() => window.dispatchEvent(new Event('focus')));

  await expect(page.getByRole('cell', { name: 'Good' })).toBeVisible();
  await expect(page.getByRole('cell', { name: 'Line A' })).toHaveCount(0);

  data.value = [{ service: 'Hosting', health: 'Slow' }];
  data.changed(gadget.id);
  await expect(page.getByRole('cell', { name: 'Slow' })).toBeVisible();
  expect(data.reads.length).toBeGreaterThanOrEqual(2);
});

test("@sync a picked dataset is what the gadget reads, and Manual is none", async ({ browser }) => {
  const server = new FakeBoardServer();
  const page = await browserOn(browser, server, baseURL());
  await new DataStub().serve(page);
  await stubBackend(page, [], {
    datasets: [{ id: 'ds-plant', name: 'Output', endpoint: { id: 'ep-plant' }, shape: 'points' }],
  });
  const saved = () => [...server.boards.values()].flatMap((copy) => copy.gadgets).map((gadget) => gadget.properties?.['dataSource'] ?? 'none');

  await createBoard(page, 'Throughput');
  await addGadget(page, 'Bar Chart');
  await expect.poll(saved).toEqual(['none']);

  const panel = await configureGadget(page);
  await panel.getByRole('button', { name: 'Data source: Manual' }).click();
  await page.getByRole('menuitem', { name: 'Output' }).click();
  await saveConfiguration(page);
  await expect.poll(saved).toEqual([{ '@type': 'DatasetSource', dataset: { id: 'ds-plant' }, updateMode: 'poll' }]);
  // The gadget follows its new source at once, and this answer's rows have no name and value to draw as bars.
  await expect(page.getByText(/does not fit this gadget/)).toBeVisible();

  await panel.getByRole('button', { name: 'Data source: Output' }).click();
  await page.getByRole('menuitem', { name: 'Manual' }).click();
  await saveConfiguration(page);
  await expect.poll(saved).toEqual(['none']);
  await expect(page.getByText(/does not fit this gadget/)).toHaveCount(0);
});

test('@sync a gadget whose data source does not answer says so, and never shows a sample as its data', async ({ browser }) => {
  const server = new FakeBoardServer();
  const page = await browserOn(browser, server, baseURL());
  const data = new DataStub();
  data.failure = "The endpoint 'Plant API' answered 500.";
  await data.serve(page);

  await createBoard(page, 'Honest data');
  await addGadget(page, 'Table');
  await expect.poll(() => [...server.boards.values()].flatMap((copy) => copy.gadgets).length).toBe(1);
  const gadget = [...server.boards.values()].flatMap((copy) => copy.gadgets)[0]!;
  server.changeGadgetElsewhere(gadget.id, {
    ...(gadget.properties as Record<string, never>),
    dataSource: { '@type': 'RestSource', endpoint: { id: 'ep-plant' }, updateMode: 'poll' },
  });
  await page.evaluate(() => window.dispatchEvent(new Event('focus')));

  await expect(page.getByText("The endpoint 'Plant API' answered 500.")).toBeVisible();
  await expect(page.getByRole('cell', { name: 'Line A' })).toHaveCount(0);

  data.failure = undefined;
  await page.getByRole('button', { name: 'Try again' }).click();
  await expect(page.getByRole('cell', { name: 'Good' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Try again' })).toHaveCount(0);

  // The source stops answering: the last values stay, and the card says that they are old.
  data.failure = "The endpoint 'Plant API' answered 503.";
  data.changed(gadget.id);
  await expect(page.getByText("Not up to date. The endpoint 'Plant API' answered 503.")).toBeVisible();
  await expect(page.getByRole('cell', { name: 'Good' })).toBeVisible();

  // An answer that a table cannot draw is not replaced with a sample either.
  data.failure = undefined;
  data.value = { total: 2, issues: [] };
  await page.getByRole('button', { name: 'Try again' }).click();
  await expect(page.getByText(/does not fit this gadget, which draws a list of rows/)).toBeVisible();
  await expect(page.getByRole('cell')).toHaveCount(0);
});
