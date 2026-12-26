import { expect, test, type Page } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { addGadget, createBoard, login } from '../support/host';

/** INC-11a: the Board Layouts panel shows the board as it is now, whatever changed it, with no reload. */

const rowsIn = (page: Page) => page.getByRole('listitem').filter({ hasText: /Row \d/ });

async function boardWithLayoutPanel(page: Page, ...gadgets: string[]): Promise<void> {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Live layout');
  for (const gadget of gadgets) await addGadget(page, gadget);
  await page.getByRole('button', { name: 'Board layout', exact: true }).click();
  await expect(rowsIn(page)).toHaveCount(1);
}

test('the layout panel follows rows as they are added, laid out, and removed', async ({ page }) => {
  await boardWithLayoutPanel(page);

  await page.getByRole('button', { name: 'Add Row' }).click();
  await expect(rowsIn(page)).toHaveCount(2);
  await page.getByRole('button', { name: 'Add Row' }).click();
  await expect(rowsIn(page)).toHaveCount(3);

  // The row just added is the one selected, so a layout applies to it.
  await expect(page.getByRole('heading', { name: 'Layout for Row 3' })).toBeVisible();
  await page.getByRole('img', { name: 'three_col_equal' }).click();
  await expect(rowsIn(page).nth(2)).toContainText('3 columns');
  await expect(rowsIn(page).nth(1)).toContainText('2 columns');

  // Removing a row above keeps the same row selected.
  await rowsIn(page).nth(0).getByRole('button', { name: 'Remove row' }).click();
  await expect(rowsIn(page)).toHaveCount(2);
  await expect(rowsIn(page).nth(1)).toContainText('3 columns');
  await expect(page.getByRole('heading', { name: 'Layout for Row 2' })).toBeVisible();

  await page.reload();
  const loginButton = page.getByRole('button', { name: 'Login' });
  if (await loginButton.isVisible()) await loginButton.click();
  await page.getByRole('button', { name: 'Board layout', exact: true }).click();
  await expect(rowsIn(page)).toHaveCount(2);
});

test('the layout panel counts gadgets as they come and go', async ({ page }) => {
  await boardWithLayoutPanel(page);
  await expect(rowsIn(page).first()).toContainText('0 gadgets');

  await addGadget(page, 'Text');
  await page.getByRole('button', { name: 'Board layout', exact: true }).click();
  await expect(rowsIn(page).first()).toContainText('1 gadget');

  // Closed first: on some hosts an open side panel covers the board.
  await page.getByRole('button', { name: 'Close board layouts panel' }).click();
  await page.getByRole('button', { name: 'Remove', exact: true }).click();
  await page.getByRole('dialog', { name: 'Remove Gadget' }).getByRole('button', { name: 'Remove' }).click();
  await expect(page.getByRole('button', { name: 'Configure', exact: true })).toHaveCount(0);
  await page.getByRole('button', { name: 'Board layout', exact: true }).click();
  await expect(rowsIn(page).first()).toContainText('0 gadgets');
});

test('a row dragged in the layout panel moves with its gadgets', async ({ page }) => {
  await boardWithLayoutPanel(page, 'Text');
  await page.getByRole('button', { name: 'Add Row' }).click();
  await expect(rowsIn(page)).toHaveCount(2);

  const handles = page.getByRole('button', { name: 'Drag to reorder row' });
  // Hovering waits until the panel has stopped sliding in, so the positions read next are the final ones.
  await handles.nth(0).hover();
  const from = (await handles.nth(0).boundingBox())!;
  const to = (await rowsIn(page).nth(1).boundingBox())!;
  await page.mouse.move(from.x + from.width / 2, from.y + from.height / 2);
  await page.mouse.down();
  await page.mouse.move(from.x + from.width / 2, from.y + from.height / 2 + 12, { steps: 4 });
  await page.mouse.move(from.x + from.width / 2, to.y + to.height - 4, { steps: 12 });
  await page.mouse.up();

  await expect(rowsIn(page).nth(0)).toContainText('0 gadgets');
  await expect(rowsIn(page).nth(1)).toContainText('1 gadget');
});

test('the columns of a full width row fit inside the board', async ({ page }) => {
  await boardWithLayoutPanel(page);
  await page.getByRole('tab', { name: 'Width' }).click();
  await page.getByText('Full width', { exact: true }).click();
  await page.getByRole('tab', { name: 'Layout' }).click();
  for (const layout of ['two_col_equal', 'two_col_wide_narrow', 'three_col_equal']) {
    await page.getByRole('img', { name: layout, exact: true }).click();
    // Wider than its container is what puts a horizontal scrollbar under the board.
    await expect
      .poll(() =>
        page.evaluate(
          (name) => [...document.querySelectorAll(`.${name}`)].filter((row) => row.scrollWidth > row.clientWidth + 1).length,
          layout
        )
      )
      .toBe(0);
  }
});
