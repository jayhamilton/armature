import { expect, test, type Page } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { addGadget, chooseTheme, closeConfiguration, configureGadget, createBoard, login, saveConfiguration } from '../support/host';

/**
 * A gadget's own "Transparent background" setting, under Card on its Configuration tab: its card loses its fill and its
 * shadow, keeps its size, and stays that way after a reload and in another theme. Other gadgets keep their cards.
 */

const card = (page: Page) => page.locator('.gadget-card').first();

/** The card's fill and shadow as the browser draws them. */
const looks = (page: Page) =>
  card(page).evaluate((element) => {
    const style = getComputedStyle(element);
    return { fill: style.backgroundColor, shadow: style.boxShadow };
  });

const CLEAR = { fill: 'rgba(0, 0, 0, 0)', shadow: 'none' };

/** Whether the browser has stored the gadget with its setting on: a page reloaded before that comes back without it. */
const stored = (page: Page) =>
  page.evaluate(
    () =>
      new Promise<boolean>((resolve, reject) => {
        const opening = indexedDB.open('armature-boards');
        opening.onerror = () => reject(opening.error);
        opening.onsuccess = () => {
          const reading = opening.result.transaction('copies').objectStore('copies').getAll();
          reading.onerror = () => reject(reading.error);
          reading.onsuccess = () => {
            opening.result.close();
            const found = JSON.stringify(reading.result).match(/"key":"transparentBackground"[^}]*"value":(true|false)/);
            resolve(found?.[1] === 'true');
          };
        };
      })
  );

test.beforeEach(async ({ page }) => {
  await stubBackend(page);
  await login(page);
  // A theme whose gadgets have cards: Report, the default, draws every gadget without one (SPEC-INC-21, 21c).
  await chooseTheme(page, 'Armature dark');
  await createBoard(page, 'Shop');
  await addGadget(page, 'Bar Chart');
  await page.waitForTimeout(1000); // the library panel closing and the card settling
});

test("a gadget has its card until its own Transparent background setting is on, and keeps its size", async ({ page }) => {
  const before = await looks(page);
  expect(before.fill).not.toBe(CLEAR.fill);
  const size = await card(page).boundingBox();

  const panel = await configureGadget(page);
  await expect(panel.getByText('Card', { exact: true })).toBeVisible();
  const setting = panel.getByRole('checkbox', { name: 'Transparent background' });
  await expect(setting).not.toBeChecked();
  await setting.check();
  await saveConfiguration(page);
  await closeConfiguration(page);

  await expect.poll(() => looks(page)).toEqual(CLEAR);
  await page.waitForTimeout(900); // the board widening again as the panel closes
  const after = await card(page).boundingBox();
  expect(after!.height).toBe(size!.height);
  await expect(page.getByRole('heading', { name: 'Bar Chart' })).toBeVisible();
  await expect(page.locator('armature-bar-chart canvas')).toBeVisible();
});

test('the setting is kept with the board, holds in another theme, and can be turned off again', async ({ page }) => {
  const panel = await configureGadget(page);
  await panel.getByRole('checkbox', { name: 'Transparent background' }).check();
  await saveConfiguration(page);
  await closeConfiguration(page);
  await expect.poll(() => stored(page)).toBe(true);

  await page.reload();
  await expect(page.getByRole('heading', { name: 'Bar Chart' })).toBeVisible();
  await expect.poll(() => looks(page)).toEqual(CLEAR);

  await chooseTheme(page, 'Cosmic');
  await expect.poll(() => looks(page)).toEqual(CLEAR);

  const again = await configureGadget(page);
  const setting = again.getByRole('checkbox', { name: 'Transparent background' });
  await expect(setting).toBeChecked();
  await setting.uncheck();
  await saveConfiguration(page);
  await closeConfiguration(page);
  await expect.poll(async () => (await looks(page)).fill).not.toBe(CLEAR.fill);
});

test('opened full size, a transparent gadget has its surface again', async ({ page }) => {
  const panel = await configureGadget(page);
  await panel.getByRole('checkbox', { name: 'Transparent background' }).check();
  await saveConfiguration(page);
  await closeConfiguration(page);
  await expect.poll(() => looks(page)).toEqual(CLEAR);

  await page.getByRole('heading', { name: 'Bar Chart' }).hover();
  await page.getByRole('button', { name: 'Open Bar Chart full size' }).click();
  await expect.poll(async () => (await looks(page)).fill).not.toBe(CLEAR.fill);
});
