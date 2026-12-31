import { expect, test } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { chooseTheme, createBoard, login } from '../support/host';

/** INC-11c: the app bar holds what concerns the app; the bar beside the board's title, what concerns the board. */

test('the board bar appears with the first board, and each function is found by its label', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  const boardBar = page.getByRole('toolbar', { name: 'Board' });
  await expect(boardBar).toHaveCount(0);

  await createBoard(page, 'Bars');
  await expect(boardBar.getByRole('button', { name: 'Add gadget' })).toHaveText(/Add gadget/);
  await expect(boardBar.getByRole('button', { name: 'Layout' })).toHaveText(/Layout/);
  await expect(page.getByText('Assistant', { exact: true }).first()).toBeVisible();
  await expect(page.getByRole('button', { name: 'Settings', exact: true })).toBeVisible();
  await expect(page.getByRole('link', { name: 'Help documentation', exact: true })).toBeVisible();
});

test('the account menu holds Appearance and logging out', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  await chooseTheme(page, 'Armature light');
  await expect(page.locator('body')).not.toHaveClass(/dark-theme/);
  await chooseTheme(page, 'Armature dark');
  await expect(page.locator('body')).toHaveClass(/dark-theme/);

  await page.getByRole('button', { name: 'Account' }).click();
  await page.getByRole('menuitem', { name: 'Log out' }).click();
  await expect(page.getByRole('button', { name: 'Login' })).toBeVisible();
});

test('on a narrow screen the bars fit, and every button keeps its name', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'A board with quite a long name for a small screen');
  await page.setViewportSize({ width: 600, height: 800 });
  for (const name of ['Open assistant', 'Settings', 'Account', 'Add gadget', 'Layout', 'More board actions']) {
    const button = page.getByRole('button', { name, exact: true });
    await expect(button).toBeVisible();
    // Polled: the bars take a moment to follow the new width.
    await expect.poll(async () => {
      const box = (await button.boundingBox())!;
      return box.x + box.width;
    }).toBeLessThanOrEqual(600);
  }
});
