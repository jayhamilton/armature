import { expect, test, type Page } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { addGadget, createBoard, login } from '../support/host';

/**
 * Configuring a gadget changes nothing's size but the board's width, which follows the panel as it opens and closes.
 * The card kept its width animation but jumped 36 px taller for its "Configuration Mode" label, and Save moved up and
 * down by about 150 px with each tab of the panel.
 */

/** Starts recording, in every frame, what `measure` gives for the first element `selector` finds. Returns a reader of the values seen. */
async function watch(page: Page, selector: string, measure: 'height' | 'box'): Promise<() => Promise<string[]>> {
  await page.evaluate(
    ({ selector, measure }) => {
      const seen = new Set<string>();
      Object.assign(window, { valuesSeen: seen, watchingValues: true });
      const step = () => {
        const box = document.querySelector(selector)?.getBoundingClientRect();
        if (box) seen.add(measure === 'height' ? String(Math.round(box.height)) : [box.top, box.left, box.width, box.height].map(Math.round).join(','));
        if ((window as unknown as { watchingValues: boolean }).watchingValues) requestAnimationFrame(step);
      };
      step();
    },
    { selector, measure }
  );
  return () =>
    page.evaluate(() => {
      Object.assign(window, { watchingValues: false });
      return [...(window as unknown as { valuesSeen: Set<string> }).valuesSeen];
    });
}

async function boardWithBarChart(page: Page): Promise<void> {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Shop');
  await addGadget(page, 'Bar Chart');
  await page.waitForTimeout(1000); // the library panel closing and the card settling
}

test('a gadget keeps its height while it is being configured', async ({ page }) => {
  await boardWithBarChart(page);
  const heights = await watch(page, '.gadget-card', 'height');
  await page.getByRole('button', { name: 'Configure', exact: true }).click();
  await expect(page.getByText('Configuration Mode')).toBeVisible();
  await page.waitForTimeout(900);
  await page.getByRole('button', { name: 'Close configuration panel' }).click();
  await expect(page.getByText('Configuration Mode')).toBeHidden();
  await page.waitForTimeout(900);
  expect(await heights()).toHaveLength(1);
});

test('Save stays in its place while the tabs of a gadget configuration change', async ({ page }) => {
  await boardWithBarChart(page);
  await page.getByRole('button', { name: 'Configure', exact: true }).click();
  const save = page.getByRole('button', { name: 'Save', exact: true });
  await expect(save).toBeVisible();
  await page.waitForTimeout(900); // the panel opening
  const boxes = await watch(page, '.config-panel .form-actions button', 'box');
  const tabs = page.locator('.config-panel [role=tab]');
  expect(await tabs.count()).toBeGreaterThan(1);
  for (const index of [1, 0]) {
    await tabs.nth(index).click();
    await page.waitForTimeout(700); // past Angular's slide
  }
  expect(await boxes()).toHaveLength(1);
});
