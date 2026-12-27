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

test("an administrator defines an endpoint, and someone else's gadget shows its data (INC-14a)", async ({ browser }) => {
  const name = `Devices ${Date.now()}`;
  const erin = await signedIn(browser, 'erin@example.com');
  const dialog = await openSettings(erin, 'Endpoints');
  await dialog.getByRole('textbox', { name: 'Name' }).fill(name);
  await dialog.getByRole('textbox', { name: 'Address' }).fill('/demo/devices/resource');
  await dialog.getByRole('button', { name: 'Test', exact: true }).click();
  await expect(dialog.getByText(/Can be drawn as it is by: .*Table/)).toBeVisible();
  await dialog.getByRole('combobox', { name: 'Tags' }).click();
  await erin.getByRole('option', { name: /^table/ }).click();
  await dialog.getByRole('button', { name: 'Add', exact: true }).click();
  await expect(dialog.getByRole('row', { name: new RegExp(name) })).toBeVisible();

  const alice = await signedIn(browser, 'alice@example.com');
  const answer = (await (await alice.request.get('/api/endpoints', { headers: { Accept: 'application/json' } })).json()) as { name: string }[];
  expect(answer.map((endpoint) => endpoint.name)).toContain(name);
  await createBoard(alice, `Data ${Date.now()}`);
  await addGadget(alice, 'Table');
  const panel = await configureGadget(alice);
  await panel.getByRole('button', { name: 'Data source: Manual' }).click();
  await alice.getByRole('menuitem', { name }).click();
  await saveConfiguration(alice);

  // The service's own field names, and none of the sample's rows.
  await expect(alice.getByRole('columnheader', { name: 'resourceStatus' })).toBeVisible();
  await expect(alice.getByRole('cell', { name: 'Line A' })).toHaveCount(0);
});
