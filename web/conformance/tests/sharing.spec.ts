import { expect, test, type Page } from '@playwright/test';
import { browserOn, FakeBoardServer, syncStatus } from '../support/board-server-stub';
import { createBoard } from '../support/host';

/**
 * SPEC-SHARE-01: a board that offers `arm:share` is shared from its menu, in a dialog that lists who holds a role,
 * shares with a member of the organization, and takes a share back. The server is core's fake, which answers
 * `/user` and `/roleAssignment` as the backend does.
 */

const baseURL = () => test.info().project.use.baseURL!;

const BOB = { id: 'u-bob', name: 'Bob Ruiz', email: 'bob@example.com' };
const CARLA = { id: 'u-carla', name: 'Carla Diaz', email: 'carla@example.com' };

async function openSharing(page: Page) {
  await page.getByRole('button', { name: 'More board actions' }).click();
  await page.getByRole('menuitem', { name: 'Share board' }).click();
  const dialog = page.getByRole('dialog', { name: 'Share board' });
  await expect(dialog).toBeVisible();
  return dialog;
}

test('@links a board is shared from its menu, and the share is taken back', async ({ browser }) => {
  const server = new FakeBoardServer();
  server.offersLinks = true;
  server.members.push(BOB, CARLA);
  const page = await browserOn(browser, server, baseURL());
  await createBoard(page, 'Quarterly review');
  await expect(syncStatus(page)).toContainText('Synced');

  const dialog = await openSharing(page);
  await expect(dialog).toContainText('Quarterly review');
  await expect(dialog).toContainText('Not shared with anyone yet.');

  await dialog.getByLabel('Person').selectOption({ label: 'Bob Ruiz (bob@example.com)' });
  await dialog.getByLabel('Role').selectOption({ label: 'Editor' });
  await dialog.getByRole('button', { name: 'Share', exact: true }).click();

  const list = dialog.getByRole('list', { name: 'People with a role' });
  await expect(list.getByRole('listitem')).toHaveCount(1);
  await expect(list.getByRole('listitem')).toContainText(['Bob Ruiz']);
  await expect(list.getByRole('listitem')).toContainText(['Editor']);
  const held = [...server.assignments.values()];
  expect(held.map((assignment) => [assignment.user.id, assignment.role.id])).toEqual([[BOB.id, 'board-editor']]);

  // Bob holds a role now, so he is no longer offered; Carla still is.
  const offered = await dialog.getByLabel('Person').locator('option').allTextContents();
  expect(offered).toContain('Carla Diaz (carla@example.com)');
  expect(offered).not.toContain('Bob Ruiz (bob@example.com)');

  await dialog.getByRole('button', { name: 'Remove Bob Ruiz' }).click();
  await expect(dialog).toContainText('Not shared with anyone yet.');
  expect(server.assignments.size).toBe(0);

  await dialog.getByRole('button', { name: 'Done' }).click();
  await expect(dialog).toHaveCount(0);
});

test('@links a refusal shows its reason in the dialog and changes nothing', async ({ browser }) => {
  const server = new FakeBoardServer();
  server.offersLinks = true;
  server.members.push(BOB);
  const page = await browserOn(browser, server, baseURL());
  await createBoard(page, 'Team board');
  await expect(syncStatus(page)).toContainText('Synced');

  const dialog = await openSharing(page);
  await dialog.getByLabel('Person').selectOption({ label: 'Bob Ruiz (bob@example.com)' });
  server.refused.add('/roleAssignment');
  await dialog.getByRole('button', { name: 'Share', exact: true }).click();
  await expect(dialog.getByRole('alert')).toContainText('You may not do this');
  expect(server.assignments.size).toBe(0);
});

test('@links a board whose server offers no arm:share shows no Share board', async ({ browser }) => {
  const server = new FakeBoardServer();
  server.offersLinks = true;
  server.withheld.add('arm:share');
  const page = await browserOn(browser, server, baseURL());
  await createBoard(page, 'Private notes');
  await expect(syncStatus(page)).toContainText('Synced');

  await page.getByRole('button', { name: 'More board actions' }).click();
  await expect(page.getByRole('menu').getByRole('menuitem')).toHaveText([/Pause editing/, /Discard draft/]);
});
