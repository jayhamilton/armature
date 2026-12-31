import { expect, test } from '@playwright/test';
import { browserOn, FakeBoardServer } from '../support/board-server-stub';
import { CapabilityStub, SITE_HEALTH_HELP } from '../support/capability-stub';
import { DataStub } from '../support/data-stub';
import { addGadget, createBoard, openSettings } from '../support/host';

/**
 * INC-06d: what a capability contributes shows in every host while the capability is live, and goes when
 * it goes. Its gadget type joins the library, the gadget's header offers the command its data links to and
 * says how running it went, and its help comes from the server. The capability's side is stubbed here.
 */

const baseURL = () => test.info().project.use.baseURL!;

test("@sync a capability's contributions come and go", async ({ browser }) => {
  const server = new FakeBoardServer();
  const page = await browserOn(browser, server, baseURL());
  const data = new DataStub();
  data.value = { value: 'Slow', label: 'Online store' };
  await data.serve(page);
  const capability = new CapabilityStub();
  await capability.serve(page);

  await createBoard(page, 'Online store');
  await addGadget(page, 'Site health');
  // The gadget is on the board (the library's card for the type is out of sight in the closed panel).
  await expect(page.getByRole('button', { name: 'Remove', exact: true })).toBeVisible();

  // The new gadget reaches the server with the type's data source, and its data then offers a command.
  await expect.poll(() => [...server.boards.values()].flatMap((copy) => copy.gadgets).length).toBe(1);
  const gadget = [...server.boards.values()].flatMap((copy) => copy.gadgets)[0]!;
  expect((gadget.properties as { dataSource?: { capability?: string } }).dataSource?.capability).toBe('hosting');
  // The site is slow, so the data now links to the support ticket command. A pull gives the gadget its
  // data link if it has none yet; the stream's change makes it read the data again if it already has one.
  data.links = { 'arm:command': [CapabilityStub.openTicket(gadget.id)] };
  server.changeGadgetElsewhere(gadget.id, gadget.properties as Record<string, never>);
  await page.evaluate(() => window.dispatchEvent(new Event('focus')));
  data.changed(gadget.id);

  await page.getByRole('button', { name: 'Commands', exact: true }).click();
  await page.getByRole('menuitem', { name: 'Open a support ticket' }).click();
  await expect(page.getByTestId('command-outcome')).toHaveText('Open a support ticket: done (TT-1)');
  expect(capability.commandsRun).toEqual([`/gadgetInstance/${gadget.id}/command/hosting.openTicket`]);

  await page.getByRole('button', { name: 'Help', exact: true }).click();
  await expect(page.getByText(SITE_HEALTH_HELP.split('\n')[2]!)).toBeVisible();
  await page.getByRole('button', { name: 'Close help panel' }).click();

  // The site is fast again: the data no longer links to the command, so the menu goes.
  data.links = {};
  data.value = { value: 'Good', label: 'Online store' };
  data.changed(gadget.id);
  await expect(page.getByRole('button', { name: 'Commands', exact: true })).toHaveCount(0);

  // The capability goes: its type leaves the library the next time it opens.
  // The panel's title keeps how many types it offers in data-count (the title itself reads "Add to this board").
  const libraryTitle = page.getByText('Add to this board', { exact: true });
  await page.getByRole('button', { name: 'Add gadget', exact: true }).click();
  const before = Number(await libraryTitle.getAttribute('data-count'));
  await page.getByRole('button', { name: 'Close gadget library panel' }).click();
  capability.live = false;
  await page.getByRole('button', { name: 'Add gadget', exact: true }).click();
  await expect(libraryTitle).toHaveAttribute('data-count', String(before - 1));
});

test('@sync the Capabilities tab offers what each capability\'s links allow and registers a manifest', async ({ browser }) => {
  const server = new FakeBoardServer();
  const page = await browserOn(browser, server, baseURL());
  const capability = new CapabilityStub();
  await capability.serve(page);

  const dialog = await openSettings(page, 'Capabilities');
  const table = dialog.getByRole('table', { name: 'Capabilities' });
  await expect(table.getByText('Hosting', { exact: true })).toBeVisible();
  await expect(table.getByText('ACTIVE', { exact: true })).toBeVisible();
  await expect(table.getByText('1 endpoint, 1 data view, 1 gadget type, 1 command, 1 setting, 1 help page')).toBeVisible();
  await expect(dialog.getByRole('button', { name: 'Enable Hosting' })).toHaveCount(0);

  await dialog.getByRole('button', { name: 'Disable Hosting' }).click();
  await expect(dialog.getByTestId('capabilities-message')).toHaveText('Hosting is disabled.');
  await expect(table.getByText('DISABLED', { exact: true })).toBeVisible();
  await expect(dialog.getByRole('button', { name: 'Disable Hosting' })).toHaveCount(0);
  await expect(dialog.getByRole('button', { name: 'Enable Hosting' })).toBeVisible();

  // A manifest with a problem is refused with where the problem is; a good one is registered.
  const manifestBox = dialog.getByRole('textbox', { name: 'Manifest' });
  await manifestBox.fill(JSON.stringify({ '@type': 'CapabilityManifest', id: 'weather' }));
  await dialog.getByRole('button', { name: 'Register', exact: true }).click();
  await expect(page.getByText('/displayName')).toBeVisible();
  await page.keyboard.press('Escape');
  await manifestBox.fill(JSON.stringify({ '@type': 'CapabilityManifest', id: 'weather', displayName: 'Weather' }));
  await dialog.getByRole('button', { name: 'Register', exact: true }).click();
  await expect(dialog.getByTestId('capabilities-message')).toHaveText('Weather is registered.');
  await expect(dialog.getByRole('button', { name: 'Activate Weather' })).toBeVisible();
  expect(capability.registered).toHaveLength(1);
});

test('@sync the Capabilities tab offers Register only when the list offers arm:register', async ({ browser }) => {
  const server = new FakeBoardServer();
  const page = await browserOn(browser, server, baseURL());
  const capability = new CapabilityStub();
  capability.canRegister = false;
  await capability.serve(page);

  const dialog = await openSettings(page, 'Capabilities');
  await expect(dialog.getByRole('table', { name: 'Capabilities' }).getByText('Hosting', { exact: true })).toBeVisible();
  await expect(dialog.getByRole('textbox', { name: 'Manifest' })).toHaveCount(0);
  await expect(dialog.getByRole('button', { name: 'Register', exact: true })).toHaveCount(0);
});
