import { expect, test, type Page } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { addGadget, createBoard, login } from '../support/host';

/** INC-16a: the boards are tabs in the top bar, and every one can be reached at any width, with or without a mouse. */

/** Boards as an earlier version kept them, so many can be made at once. */
const withBoards = (page: Page, titles: string[]) => page.addInitScript((names) => {
  if (localStorage.getItem('boardPreferences') !== null || localStorage.getItem('boardCollection') !== null) return;
  const boardList = names.map((title, index) => ({
    id: index + 1, title, description: '', structure: 'two_col_equal', relationship: 0, tabs: [{ title, id: index + 1 }], icon: 'dashboard',
    rows: [{ structure: 'two_col_equal', columns: [{ gadgets: [] }, { gadgets: [] }] }],
  }));
  localStorage.setItem('boardCollection', JSON.stringify({ lastSelectedBoard: 1, boardList }));
}, titles);

const boards = (page: Page) => page.getByRole('navigation', { name: 'Boards' });

test('a board opens from its tab with the keyboard', async ({ page }) => {
  await stubBackend(page);
  await withBoards(page, ['Orders', 'Returns']);
  await login(page);
  await expect(page.getByRole('button', { name: 'All boards' })).toHaveCount(0);
  await boards(page).getByRole('button', { name: 'Orders' }).focus();
  await page.keyboard.press('Tab');
  await page.keyboard.press('Enter');
  await expect(boards(page).locator('[aria-current="page"]')).toContainText('Returns');
});

test('boards that do not fit are in the menu of all boards, and the one picked scrolls into view', async ({ page }) => {
  await stubBackend(page);
  await withBoards(page, Array.from({ length: 14 }, (_, index) => `Online store ${index + 1}`));
  await login(page);
  const last = boards(page).getByRole('button', { name: 'Online store 14' });
  await expect(last).not.toBeInViewport();

  await page.getByRole('button', { name: 'All boards' }).click();
  await page.getByRole('menuitem', { name: 'Online store 14' }).click();
  await expect(boards(page).locator('[aria-current="page"]')).toContainText('Online store 14');
  await expect(last).toBeInViewport({ ratio: 0.9 });
});

test('on a small screen the columns of a board stack', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Pocket');
  await addGadget(page, 'Text');
  const columns = page.locator('.board-row').first().locator('> *');
  const places = async () => {
    const [first, second] = await Promise.all([columns.nth(0).boundingBox(), columns.nth(1).boundingBox()]);
    return { side: second!.x > first!.x + 50, below: second!.y >= first!.y + first!.height };
  };
  await expect.poll(places).toEqual({ side: true, below: false });
  await page.setViewportSize({ width: 390, height: 800 });
  await expect.poll(places).toEqual({ side: false, below: true });
});
