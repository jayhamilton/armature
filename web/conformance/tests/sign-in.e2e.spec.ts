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
  const name = `Servers ${Date.now()}`;
  const erin = await signedIn(browser, 'erin@example.com');
  const dialog = await openSettings(erin, 'Endpoints');
  await dialog.getByRole('textbox', { name: 'Name' }).fill(name);
  await dialog.getByRole('textbox', { name: 'Address' }).fill('/demo/servers/server');
  await dialog.getByRole('button', { name: 'Test', exact: true }).click();
  await expect(dialog.getByText(/Can be drawn as it is by: .*Table/)).toBeVisible();
  await dialog.getByRole('button', { name: 'Add', exact: true }).click();
  await expect(dialog.getByRole('row', { name: new RegExp(name) })).toBeVisible();

  const alice = await signedIn(browser, 'alice@example.com');
  await createBoard(alice, `Data ${Date.now()}`);
  const datasets = await openSettings(alice, 'Datasets');
  await datasets.getByRole('combobox', { name: 'Endpoint', exact: true }).selectOption(name);
  await datasets.getByRole('button', { name: 'Read', exact: true }).click();
  await expect(datasets.getByRole('group', { name: 'Preview' }).getByRole('columnheader', { name: 'role' })).toBeVisible();
  await datasets.getByRole('combobox', { name: 'What to show' }).selectOption({ label: 'How many rows there are of each…' });
  await datasets.getByRole('combobox', { name: 'Of each' }).selectOption('/role');
  await datasets.getByRole('textbox', { name: 'Name', exact: true }).fill(`${name} by role`);
  await datasets.getByRole('button', { name: 'Save dataset' }).click();
  await expect(datasets.getByRole('row', { name: new RegExp(`${name} by role`) })).toBeVisible();
  await datasets.getByRole('button', { name: 'Close' }).click();

  await addGadget(alice, 'Table');
  const panel = await configureGadget(alice);
  await panel.getByRole('button', { name: 'Data source: Manual' }).click();
  await alice.getByRole('menuitem', { name: `${name} by role` }).click();
  await saveConfiguration(alice);

  // The server's count, and none of the sample's rows.
  await expect(alice.getByRole('columnheader', { name: 'value' })).toBeVisible();
  await expect(alice.getByRole('cell', { name: 'Line A' })).toHaveCount(0);
});

test('an owner shares a board with a colleague from its menu, and takes it back (SPEC-SHARE-01)', async ({ browser }) => {
  const title = `Shared ${Date.now()}`;
  const alice = await signedIn(browser, 'alice@example.com');
  await createBoard(alice, title);
  await expect(syncStatus(alice)).toContainText('Synced');

  await alice.getByRole('button', { name: 'More board actions' }).click();
  await alice.getByRole('menuitem', { name: 'Share board' }).click();
  const dialog = alice.getByRole('dialog', { name: 'Share board' });
  await dialog.getByLabel('Person').selectOption({ label: 'Bob (bob@example.com)' });
  await dialog.getByLabel('Role').selectOption({ label: 'Viewer' });
  await dialog.getByRole('button', { name: 'Share', exact: true }).click();
  const list = dialog.getByRole('list', { name: 'People with a role' });
  await expect(list.getByRole('listitem')).toHaveCount(1);
  await expect(list.getByRole('listitem')).toContainText(['Viewer']);

  const bob = await signedIn(browser, 'bob@example.com');
  await expect(bob.getByRole('navigation')).toContainText(title);

  await dialog.getByRole('button', { name: 'Remove Bob' }).click();
  await expect(dialog).toContainText('Not shared with anyone yet.');
  await expect
    .poll(async () => {
      const boards = (await (await bob.request.get('/board', { headers: { Accept: 'application/json' } })).json()) as { title: string }[];
      return boards.map((board) => board.title);
    })
    .not.toContain(title);
});
