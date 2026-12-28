import { expect, test } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { addGadget, createBoard, login } from '../support/host';

test.beforeEach(async ({ page }) => {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Shop');
  await addGadget(page, 'Bar Chart');
});

const shown = (page: import('@playwright/test').Page) =>
  page.locator('.gadget-actions').evaluate((actions) => Number(getComputedStyle(actions).opacity));

test("a gadget's buttons appear when it is pointed at or reached with the keyboard (INC-16b)", async ({ page }) => {
  await page.mouse.move(2, 2);
  await expect.poll(() => shown(page)).toBe(0);
  await page.getByRole('heading', { name: 'Bar Chart' }).hover();
  await expect.poll(() => shown(page)).toBe(1);
  await page.mouse.move(2, 2);
  await expect.poll(() => shown(page)).toBe(0);

  await page.getByRole('button', { name: 'Move Bar Chart' }).focus();
  await expect.poll(() => shown(page)).toBe(1);
  await page.keyboard.press('Tab');
  await expect(page.getByRole('button', { name: 'Help', exact: true }).last()).toBeFocused();
});

test('on a small screen the buttons stay, and the title ends before them (INC-16b)', async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 800 });
  await page.mouse.move(2, 2);
  await expect.poll(() => shown(page)).toBe(1);
  const title = await page.getByRole('heading', { name: 'Bar Chart' }).boundingBox();
  const actions = await page.locator('.gadget-actions').boundingBox();
  expect(title!.x + title!.width).toBeLessThanOrEqual(actions!.x);
});

test('a chart is drawn again in the colors of dark mode (INC-16b)', async ({ page }) => {
  const canvas = page.locator('armature-bar-chart canvas');
  await expect(canvas).toBeVisible();
  const picture = () => canvas.evaluate((element) => (element as HTMLCanvasElement).toDataURL());
  await page.waitForTimeout(900); // the bars have grown
  const light = await picture();
  await page.getByRole('button', { name: 'Account' }).click();
  await page.getByRole('menuitem', { name: 'Switch to dark mode' }).click();
  await expect.poll(picture).not.toBe(light);
});
