import { expect, test, type Page } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { FakeBoardServer, serveBoards } from '../support/board-server-stub';
import { addGadget, chooseTheme, createBoard, login } from '../support/host';

/** SPEC-INC-17: one theme for the whole app, chosen in the account menu's Appearance dialog. */

const theme = (page: Page) => page.locator('body').getAttribute('data-theme');
const variable = (page: Page, name: string) =>
  page.locator('body').evaluate((body, name) => getComputedStyle(body).getPropertyValue(name).trim(), name);

test('Appearance offers the six themes, with Report chosen for someone who never chose', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  expect(await theme(page)).toBe('report');
  await page.getByRole('button', { name: 'Account' }).click();
  await page.getByRole('menuitem', { name: 'Appearance' }).click();
  const dialog = page.getByRole('dialog', { name: 'Appearance' });
  const choices = dialog.getByRole('radio');
  await expect(choices).toHaveCount(6);
  for (const name of ['Report', 'Armature dark', 'Armature light', 'Light', 'Corporate', 'Cosmic']) {
    await expect(dialog.getByRole('radio', { name: new RegExp(`^${name}\\b`) })).toBeVisible();
  }
  await expect(dialog.getByRole('radio', { name: /^Report\b/ })).toHaveAttribute('aria-checked', 'true');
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

test("Report reads like a report: the day above the board's title, serif headlines, and sections under a rule (21c)", async ({ page }) => {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Shop');
  await addGadget(page, 'Bar Chart');
  await chooseTheme(page, 'Armature dark');
  await expect(page.locator('.banner-kicker')).toBeHidden();

  await chooseTheme(page, 'Report');
  expect(await theme(page)).toBe('report');
  await expect(page.locator('body')).not.toHaveClass(/dark-theme/);
  expect(await variable(page, '--app-card-radius')).toBe('0px');
  expect(await variable(page, '--app-font-headline')).toContain('Source Serif 4');
  await expect(page.locator('.banner-kicker')).toBeVisible();
  await expect(page.locator('.banner-title')).toHaveCSS('font-family', /Source Serif 4/);
  await expect(page.locator('.gadget-title').first()).toHaveCSS('font-family', /Source Serif 4/);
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

test("a signed in person's saved theme follows them to a new browser, and a new choice is saved for them (17c)", async ({ browser }) => {
  const context = await browser.newContext({ baseURL: test.info().project.use.baseURL!, viewport: { width: 1400, height: 900 } });
  await serveBoards(context, new FakeBoardServer());
  const saved: string[] = [];
  await context.route(
    (url) => url.pathname === '/appearance/me',
    async (route) => {
      const request = route.request();
      if (request.method() === 'PUT') saved.push((JSON.parse(request.postData()!) as { theme: string }).theme);
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ id: 'me', href: '/appearance/me', '@type': 'Appearance', theme: saved.at(-1) ?? 'cosmic', themes: [] }),
      });
    }
  );
  const page = await context.newPage();
  await page.goto('/');
  await expect(page.getByRole('button', { name: 'Settings', exact: true })).toBeVisible();
  await expect.poll(() => theme(page)).toBe('cosmic');

  await chooseTheme(page, 'Light');
  await expect.poll(() => saved).toEqual(['light']);
  await context.close();
});
