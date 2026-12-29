import { expect, test, type Page } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { login, openSettings } from '../support/host';

/**
 * Each tab of the Settings dialog has a help link, named for the open tab, that opens the help side panel inside the
 * dialog on that tab's page (docs/help/settings). The dialog keeps its size and place.
 */

const TABS = ['Application', 'Boards', 'Endpoints', 'Datasets', 'Capabilities'] as const;

/** The dialog's box, rounded: top, left, width, height. */
async function boxOf(page: Page): Promise<string> {
  const box = (await page.getByRole('dialog', { name: 'Configuration' }).boundingBox())!;
  return [box.y, box.x, box.width, box.height].map(Math.round).join(',');
}

test("each Settings tab's help link opens the help side panel on that tab", async ({ page }) => {
  await stubBackend(page);
  await login(page);

  for (const tab of TABS) {
    const dialog = await openSettings(page, tab);
    const link = dialog.getByRole('button', { name: `Help with ${tab}`, exact: true });
    await expect(link).toHaveAttribute('aria-expanded', 'false');
    await link.click();

    const help = dialog.getByRole('complementary', { name: `Help: ${tab} tab` });
    await expect(help.getByRole('heading', { name: `${tab} tab` })).toBeVisible();
    await expect(link).toHaveAttribute('aria-expanded', 'true');

    await help.getByRole('button', { name: 'Close help' }).click();
    await expect(help).toBeHidden();
    await dialog.getByRole('button', { name: 'Close', exact: true }).click();
    await expect(dialog).toBeHidden();
  }
});

test('the help side panel follows the tab, and the dialog keeps its size and place', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  const dialog = await openSettings(page, 'Endpoints');
  await page.waitForTimeout(600); // the dialog's opening animation
  const before = await boxOf(page);

  await dialog.getByRole('button', { name: 'Help with Endpoints', exact: true }).click();
  await expect(dialog.getByRole('heading', { name: 'Endpoints tab' })).toBeVisible();
  // The open tab makes room beside the panel, and is still in full view.
  await expect(dialog.getByRole('tabpanel', { name: 'Endpoints' })).toBeVisible();

  await dialog.getByRole('tab', { name: 'Datasets' }).click();
  await expect(dialog.getByRole('complementary', { name: 'Help: Datasets tab' })).toBeVisible();
  await expect(dialog.getByRole('heading', { name: 'Datasets tab' })).toBeVisible();
  await expect(dialog.getByRole('button', { name: 'Help with Datasets', exact: true })).toHaveAttribute('aria-expanded', 'true');

  expect(await boxOf(page)).toBe(before);

  // The same link closes it again.
  await dialog.getByRole('button', { name: 'Help with Datasets', exact: true }).click();
  await expect(dialog.getByRole('complementary', { name: 'Help: Datasets tab' })).toBeHidden();
  expect(await boxOf(page)).toBe(before);
});

test("a Settings tab's help opens its links on the guides site, in a new tab", async ({ page, context }) => {
  await context.route('**/armature/tasks/define-an-endpoint', (route) =>
    route.fulfill({ contentType: 'text/html', body: '<h1>Define an endpoint</h1>' })
  );
  await stubBackend(page);
  await login(page);
  const dialog = await openSettings(page, 'Endpoints');
  await dialog.getByRole('button', { name: 'Help with Endpoints', exact: true }).click();

  const opened = context.waitForEvent('page');
  await dialog.getByRole('complementary', { name: 'Help: Endpoints tab' }).getByRole('link', { name: 'Define an endpoint' }).click();
  await expect((await opened).getByRole('heading', { name: 'Define an endpoint' })).toBeVisible();
  // The app stays where it was, with the help still open beside the tab.
  await expect(dialog.getByRole('heading', { name: 'Endpoints tab' })).toBeVisible();
});

test('closing the dialog closes its help, so it opens again without it', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  let dialog = await openSettings(page, 'Boards');
  await dialog.getByRole('button', { name: 'Help with Boards', exact: true }).click();
  await expect(dialog.getByRole('heading', { name: 'Boards tab' })).toBeVisible();
  await dialog.getByRole('button', { name: 'Close', exact: true }).click();
  await expect(dialog).toBeHidden();

  dialog = await openSettings(page, 'Boards');
  await expect(dialog.getByRole('complementary', { name: 'Help: Boards tab' })).toBeHidden();
});
