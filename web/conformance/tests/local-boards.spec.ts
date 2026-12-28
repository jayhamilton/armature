import { expect, test } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { addGadget, createBoard, login, openSettings } from '../support/host';

/**
 * INC-01d2: boards live in IndexedDB through @armature/core's engine. They survive a reload, and
 * boards an earlier version kept in localStorage are moved in on the first start.
 */

test('a board and its gadget are still there after a reload', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Kept after reload');
  await addGadget(page, 'Text');
  await expect(page.getByRole('button', { name: 'Configure', exact: true })).toHaveCount(1);

  await page.reload();
  const loginButton = page.getByRole('button', { name: 'Login' });
  if (await loginButton.isVisible()) {
    await loginButton.click();
  }
  await expect(page.getByRole('navigation')).toContainText('Kept after reload');
  await expect(page.getByRole('button', { name: 'Configure', exact: true })).toHaveCount(1);
});

test('the menu highlights the board on screen after one is made or deleted', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  const current = page.getByRole('navigation').locator('[aria-current="page"]');
  await createBoard(page, 'First board');
  await expect(current).toContainText('First board');
  await createBoard(page, 'Second board');
  await expect(current).toHaveCount(1);
  await expect(current).toContainText('Second board');

  const dialog = await openSettings(page, 'Boards');
  await dialog.getByRole('row', { name: /Second board/ }).getByRole('button', { name: /^delete$/i }).click();
  await page.getByRole('dialog').filter({ hasText: 'This cannot be undone' }).getByRole('button', { name: /^delete$/i }).click();
  await expect(dialog.getByRole('row', { name: /Second board/ })).toHaveCount(0);
  await dialog.getByRole('button', { name: 'Close', exact: true }).click();
  await expect(page.getByRole('navigation')).not.toContainText('Second board');
  await expect(current).toHaveCount(1);
  await expect(current).toContainText('First board');
});

test('boards saved by an earlier version appear after the upgrade', async ({ page }) => {
  // What an earlier version left in localStorage: one blob holding every board.
  await page.addInitScript(() => {
    if (localStorage.getItem('boardPreferences') === null && localStorage.getItem('boardCollection') === null) {
      const board = (id: number, title: string) => ({
        id,
        title,
        description: '',
        structure: 'two_col_equal',
        relationship: 0,
        tabs: [{ title, id }],
        icon: 'dashboard',
        rows: [{ structure: 'two_col_equal', columns: [{ gadgets: [] }, { gadgets: [] }] }],
      });
      localStorage.setItem(
        'boardCollection',
        JSON.stringify({ lastSelectedBoard: 1700000000002, boardList: [board(1700000000001, 'Line one'), board(1700000000002, 'Line two')] })
      );
    }
  });
  await stubBackend(page);
  await login(page);

  const boardList = page.getByRole('navigation');
  await expect(boardList).toContainText('Line one');
  await expect(boardList).toContainText('Line two');
  expect(await page.evaluate(() => localStorage.getItem('boardCollection'))).toBeNull();
});
