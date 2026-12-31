import { expect, test } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { login, openSettings } from '../support/host';

/**
 * The app's subtitle: under the title on the sign in page, and in the browser tab. The working app's top bar shows the
 * title alone, so it stays calm (SPEC-INC-21, 21b).
 */

const SUBTITLE = 'A dynamic genai dashboard framework';

test('the sign in page and the browser tab show the title with its subtitle', async ({ page }) => {
  await stubBackend(page);
  await page.goto('/');
  await expect(page.getByText('Armature', { exact: true })).toBeVisible();
  await expect(page).toHaveTitle(`Armature · ${SUBTITLE}`);
});

test('the top bar shows the title alone, and the browser tab keeps the subtitle', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  await expect(page.getByText('Armature', { exact: true }).first()).toBeVisible();
  await expect(page.getByText(SUBTITLE, { exact: true })).toHaveCount(0);
  await expect(page).toHaveTitle(`Armature · ${SUBTITLE}`);
});

test('the subtitle can be changed, cleared and put back in the Application tab', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  let dialog = await openSettings(page, 'Application');
  const field = dialog.getByRole('textbox', { name: 'Application subtitle' });
  await expect(field).toHaveValue(SUBTITLE);

  await field.fill('Boards for the operations team');
  // The subtitle row's own Save: the second one in the tab.
  await dialog.getByRole('button', { name: 'Save' }).nth(1).click();
  await dialog.getByRole('button', { name: 'Close', exact: true }).click();
  await expect(dialog).toBeHidden();
  await expect(page).toHaveTitle('Armature · Boards for the operations team');

  dialog = await openSettings(page, 'Application');
  await dialog.getByRole('textbox', { name: 'Application subtitle' }).fill('');
  await dialog.getByRole('button', { name: 'Save' }).nth(1).click();
  await dialog.getByRole('button', { name: 'Close', exact: true }).click();
  await expect(dialog).toBeHidden();
  await expect(page).toHaveTitle('Armature');

  // Kept in this browser, empty included.
  await page.reload();
  await expect(page).toHaveTitle('Armature');
  const loginButton = page.getByRole('button', { name: 'Login' });
  await expect(page.getByRole('button', { name: 'Settings', exact: true }).or(loginButton)).toBeVisible();
  if (await loginButton.isVisible()) await login(page);

  dialog = await openSettings(page, 'Application');
  await dialog.getByRole('button', { name: 'Reset to default' }).nth(1).click();
  await expect(dialog.getByRole('textbox', { name: 'Application subtitle' })).toHaveValue(SUBTITLE);
  await dialog.getByRole('button', { name: 'Close', exact: true }).click();
  await expect(dialog).toBeHidden();
  await expect(page).toHaveTitle(`Armature · ${SUBTITLE}`);
});
