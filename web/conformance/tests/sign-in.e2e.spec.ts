import { expect, test, type Browser, type Page } from '@playwright/test';
import { syncStatus } from '../support/board-server-stub';
import { addGadget, configureGadget, createBoard, openSettings, saveConfiguration } from '../support/host';

/**
 * INC-01d3, end to end against the real backend: the host signs in through the backend for frontend
 * (Armature's own issuer and its sign in form), and a board made in one browser reaches the server and
 * another browser. Runs only where a backend is up, in the "Sign in end to end" workflow, which sets
 * ARMATURE_E2E_BACKEND; the rest of the suite never needs one.
 */

test.skip(!process.env.ARMATURE_E2E_BACKEND, 'needs a running backend (ARMATURE_E2E_BACKEND)');

const PASSWORD = process.env.ARMATURE_DEMO_PASSWORD ?? 'armature-demo';

async function signedIn(browser: Browser, email: string): Promise<Page> {
  const context = await browser.newContext({ baseURL: test.info().project.use.baseURL, viewport: { width: 1400, height: 900 } });
  const page = await context.newPage();
  await page.goto('/');
  await page.getByRole('button', { name: 'Sign in' }).click();
  // Armature's issuer: its own page on the backend's address.
  await page.getByLabel('Username').fill(email);
  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('button', { name: 'Settings', exact: true })).toBeVisible();
  return page;
}

test('a person signs in through the backend, and their board reaches another browser', async ({ browser }) => {
  const title = `Signed in ${Date.now()}`;
  const laptop = await signedIn(browser, 'alice@example.com');
  await createBoard(laptop, title);

  await expect
    .poll(async () => {
      const boards = (await (await laptop.request.get('/board', { headers: { Accept: 'application/json' } })).json()) as { title: string }[];
      return boards.map((board) => board.title);
    })
    .toContain(title);
  await expect(syncStatus(laptop)).toContainText('Synced');

  const phone = await signedIn(browser, 'alice@example.com');
  await expect(phone.getByRole('navigation')).toContainText(title);
});

test("an administrator defines an endpoint, someone else makes a dataset of it, and their gadgets show it (INC-14)", async ({ browser }) => {
  const name = `Devices ${Date.now()}`;
  const erin = await signedIn(browser, 'erin@example.com');
  const dialog = await openSettings(erin, 'Endpoints');
  await dialog.getByRole('textbox', { name: 'Name' }).fill(name);
  await dialog.getByRole('textbox', { name: 'Address' }).fill('/demo/devices/resource');
  await dialog.getByRole('button', { name: 'Test', exact: true }).click();
  await expect(dialog.getByText(/Can be drawn as it is by: .*Table/)).toBeVisible();
  await dialog.getByRole('button', { name: 'Add', exact: true }).click();
  await expect(dialog.getByRole('row', { name: new RegExp(name) })).toBeVisible();

  const alice = await signedIn(browser, 'alice@example.com');
  await createBoard(alice, `Data ${Date.now()}`);
  const datasets = await openSettings(alice, 'Datasets');
  await datasets.getByRole('combobox', { name: 'Endpoint', exact: true }).selectOption(name);
  await datasets.getByRole('button', { name: 'Read', exact: true }).click();
  await expect(datasets.getByRole('group', { name: 'Preview' }).getByRole('columnheader', { name: 'resourceStatus' })).toBeVisible();
  await datasets.getByRole('combobox', { name: 'What to show' }).selectOption({ label: 'How many rows there are of each…' });
  await datasets.getByRole('combobox', { name: 'Of each' }).selectOption('/resourceStatus');
  await datasets.getByRole('textbox', { name: 'Name', exact: true }).fill(`${name} by status`);
  await datasets.getByRole('button', { name: 'Save dataset' }).click();
  await expect(datasets.getByRole('row', { name: new RegExp(`${name} by status`) })).toBeVisible();
  await datasets.getByRole('button', { name: 'Close' }).click();

  await addGadget(alice, 'Table');
  const panel = await configureGadget(alice);
  await panel.getByRole('button', { name: 'Data source: Manual' }).click();
  await alice.getByRole('menuitem', { name: `${name} by status` }).click();
  await saveConfiguration(alice);

  // The server's count, and none of the sample's rows.
  await expect(alice.getByRole('columnheader', { name: 'value' })).toBeVisible();
  await expect(alice.getByRole('cell', { name: 'Line A' })).toHaveCount(0);
});
