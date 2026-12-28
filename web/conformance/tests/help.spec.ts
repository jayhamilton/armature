import { expect, test } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { addGadget, createBoard, login } from '../support/host';

test('the login page opens the help documentation in a new tab', async ({ page, context }) => {
  await context.route('**/armature/', (route) => route.fulfill({ contentType: 'text/html', body: '<h1>Armature help</h1>' }));
  await page.goto('/');

  const opened = context.waitForEvent('page');
  await page.getByRole('link', { name: 'Help documentation' }).click();
  await expect((await opened).getByRole('heading', { name: 'Armature help' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Login' })).toBeVisible();
});

test('the toolbar opens the help documentation in a new tab', async ({ page, context }) => {
  await context.route('**/armature/', (route) => route.fulfill({ contentType: 'text/html', body: '<h1>Armature help</h1>' }));
  await login(page);

  const opened = context.waitForEvent('page');
  await page.getByRole('link', { name: 'Help documentation' }).click();
  await expect((await opened).getByRole('heading', { name: 'Armature help' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Settings', exact: true })).toBeVisible();
});

test("a gadget's help page opens its links on the guides site, in a new tab", async ({ page, context }) => {
  await context.route('**/armature/tasks/connect-a-gadget-to-data', (route) =>
    route.fulfill({ contentType: 'text/html', body: '<h1>Connect a gadget to data</h1>' })
  );
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Help links');
  await addGadget(page, 'Table');

  await page.getByRole('button', { name: 'Help', exact: true }).click();
  const opened = context.waitForEvent('page');
  await page.getByRole('link', { name: 'Connect a gadget to data' }).click();
  await expect((await opened).getByRole('heading', { name: 'Connect a gadget to data' })).toBeVisible();
  // The app stays where it was.
  await expect(page.getByRole('button', { name: 'Close help panel' })).toBeVisible();
});
