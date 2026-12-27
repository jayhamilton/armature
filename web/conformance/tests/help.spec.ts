import { expect, test } from '@playwright/test';
import { login } from '../support/host';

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
