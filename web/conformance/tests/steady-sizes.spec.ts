import { expect, test, type Locator, type Page } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { createBoard, login, openSettings } from '../support/host';

/**
 * Parts of the app that should hold their size while what is inside them changes.
 * A box that grows or shrinks on every change makes the screen jump, most of all a
 * dialog, which is centered and so moves at the top and the bottom at once.
 */

/** Starts recording the element's box (top, left, width, height) in every frame. Returns a reader of the boxes seen. */
async function watchBox(page: Page, element: Locator): Promise<() => Promise<string[]>> {
  await element.evaluate((node) => {
    const seen = new Set<string>();
    Object.assign(window, { boxesSeen: seen, watchingBoxes: true });
    const step = () => {
      const box = node.getBoundingClientRect();
      seen.add([box.top, box.left, box.width, box.height].map(Math.round).join(','));
      if ((window as unknown as { watchingBoxes: boolean }).watchingBoxes) requestAnimationFrame(step);
    };
    step();
  });
  return () =>
    page.evaluate(() => {
      Object.assign(window, { watchingBoxes: false });
      return [...(window as unknown as { boxesSeen: Set<string> }).boxesSeen];
    });
}

test('the Configuration dialog keeps its size and place while its tabs change', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Shop');
  const dialog = await openSettings(page, 'Application');
  await page.waitForTimeout(600); // the dialog's opening animation

  const boxes = await watchBox(page, dialog);
  for (const tab of ['Boards', 'Endpoints', 'Datasets', 'Capabilities', 'Application'] as const) {
    await dialog.getByRole('tab', { name: tab }).click();
    await expect(dialog.getByRole('tabpanel', { name: tab })).toBeVisible();
    await page.waitForTimeout(700); // past Angular's slide and any data the tab loads
  }

  expect(await boxes()).toHaveLength(1);
});
