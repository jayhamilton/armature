import { expect, test, type Page } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { addGadget, chooseTheme, createBoard, login } from '../support/host';

/** SPEC-INC-17: one theme for the whole app, chosen in the account menu's Appearance dialog. */

const theme = (page: Page) => page.locator('body').getAttribute('data-theme');
const variable = (page: Page, name: string) =>
  page.locator('body').evaluate((body, name) => getComputedStyle(body).getPropertyValue(name).trim(), name);

test('Appearance offers the five themes, with Armature dark chosen for someone who never chose', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  expect(await theme(page)).toBe('armature-dark');
  await page.getByRole('button', { name: 'Account' }).click();
  await page.getByRole('menuitem', { name: 'Appearance' }).click();
  const dialog = page.getByRole('dialog', { name: 'Appearance' });
  const choices = dialog.getByRole('radio');
  await expect(choices).toHaveCount(5);
  for (const name of ['Armature dark', 'Armature light', 'Light', 'Corporate', 'Cosmic']) {
    await expect(dialog.getByRole('radio', { name: new RegExp(`^${name}\\b`) })).toBeVisible();
  }
  await expect(dialog.getByRole('radio', { name: /^Armature dark\b/ })).toHaveAttribute('aria-checked', 'true');
});

test('a theme changes the top bar, the cards, and the logo, and is still chosen after a reload', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Shop');
  await addGadget(page, 'Bar Chart');

  await chooseTheme(page, 'Corporate');
  expect(await theme(page)).toBe('corporate');
  await expect(page.locator('body')).not.toHaveClass(/dark-theme/);
  expect(await variable(page, '--app-bar')).toBe('#ffffff');
  expect(await variable(page, '--app-card-radius')).toBe('4px');
  // The logo follows the theme: dark blue on Corporate's white top bar.
  await expect(page.locator('.app-logo')).toHaveCSS('color', 'rgb(31, 78, 121)');

  await chooseTheme(page, 'Cosmic');
  await expect(page.locator('body')).toHaveClass(/dark-theme/);
  expect(await variable(page, '--app-subject-1')).toBe('#a16eff');

  await page.reload();
  expect(await theme(page)).toBe('cosmic');
  expect(await variable(page, '--app-surface')).toBe('#252547');
});

test('a browser that chose light mode before themes starts in Armature light', async ({ page }) => {
  await page.addInitScript(() => {
    if (!localStorage.getItem('armatureTheme')) localStorage.setItem('isDarkTheme', 'false');
  });
  await stubBackend(page);
  await login(page);
  expect(await theme(page)).toBe('armature-light');
  await expect(page.locator('body')).not.toHaveClass(/dark-theme/);
});
