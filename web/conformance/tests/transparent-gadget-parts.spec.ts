import { expect, test, type Page } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { addGadget, chooseTheme, closeConfiguration, configureGadget, createBoard, login, openSettings, saveConfiguration } from '../support/host';

/**
 * Review entry 18: on a transparent gadget, the parts of the gadget that are solid match the page rather than the card.
 * A table's heading row stays solid, to cover the rows scrolling under it, and was drawn in the card's surface color, so
 * a transparent Table showed a band of card across its top. The host's card now says what the gadget sits on
 * (`--gadget-surface`: its card, or the page when the card is transparent), and the heading row is drawn in that, for
 * the gadget's own Transparent background setting and the app's Transparent card backgrounds setting, in dark themes.
 */

/** A color as the browser computes it, for a CSS value such as var(--app-background). */
const resolved = (page: Page, value: string) =>
  page.evaluate((value) => {
    const probe = document.createElement('div');
    probe.style.background = value;
    document.body.append(probe);
    const color = getComputedStyle(probe).backgroundColor;
    probe.remove();
    return color;
  }, value);

const heading = (page: Page) => page.locator('armature-table th').first().evaluate((cell) => getComputedStyle(cell).backgroundColor);

test.beforeEach(async ({ page }) => {
  await stubBackend(page);
  await login(page);
  await chooseTheme(page, 'Armature dark');
  await createBoard(page, 'Shop');
  await addGadget(page, 'Table');
  await page.waitForTimeout(1000); // the library panel closing and the card settling
});

test("a transparent Table's heading row is the page's color, not a band of card", async ({ page }) => {
  await expect(page.locator('armature-table th').first()).toBeVisible();
  const surface = await resolved(page, 'var(--app-surface)');
  const background = await resolved(page, 'var(--app-background)');
  expect(surface).not.toBe(background);
  expect(await heading(page)).toBe(surface);

  const panel = await configureGadget(page);
  await panel.getByRole('checkbox', { name: 'Transparent background' }).check();
  await saveConfiguration(page);
  await closeConfiguration(page);
  await expect.poll(() => heading(page)).toBe(background);

  await chooseTheme(page, 'Cosmic');
  await expect.poll(async () => (await heading(page)) === (await resolved(page, 'var(--app-background)'))).toBe(true);
});

test("with the app's Transparent card backgrounds on, a Table's heading row is the page's color", async ({ page }) => {
  await expect(page.locator('armature-table th').first()).toBeVisible();
  const dialog = await openSettings(page, 'Application');
  await dialog.getByLabel('Transparent card backgrounds').click();
  await dialog.getByRole('button', { name: 'Close', exact: true }).click();
  await expect(dialog).toBeHidden();
  await expect.poll(() => heading(page)).toBe(await resolved(page, 'var(--app-background)'));
});
