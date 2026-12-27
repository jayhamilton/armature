import { expect, test, type Page } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { addGadget, createBoard, login } from '../support/host';

/**
 * The Board Layouts panel shows the board as it is now, whatever changed it, with no reload (INC-11a), and
 * gives each row its own columns and width (INC-11b).
 */

const rowsIn = (page: Page) => page.getByRole('listitem').filter({ hasText: /Row \d/ });

async function boardWithLayoutPanel(page: Page, ...gadgets: string[]): Promise<void> {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Live layout');
  for (const gadget of gadgets) await addGadget(page, gadget);
  await page.getByRole('button', { name: 'Layout', exact: true }).click();
  await expect(rowsIn(page)).toHaveCount(1);
}

test('the layout panel follows rows as they are added, laid out, and removed', async ({ page }) => {
  await boardWithLayoutPanel(page);

  await page.getByRole('button', { name: 'Add Row' }).click();
  await expect(rowsIn(page)).toHaveCount(2);
  await page.getByRole('button', { name: 'Add Row' }).click();
  await expect(rowsIn(page)).toHaveCount(3);

  // The row just added is the one selected, so a layout applies to it.
  await expect(page.getByRole('heading', { name: 'Row 3 columns' })).toBeVisible();
  await page.getByRole('button', { name: 'Three equal columns' }).click();
  await expect(rowsIn(page).nth(2)).toContainText('3 columns');
  await expect(rowsIn(page).nth(1)).toContainText('2 columns');

  // Removing a row above keeps the same row selected.
  await rowsIn(page).nth(0).getByRole('button', { name: 'Remove row' }).click();
  await expect(rowsIn(page)).toHaveCount(2);
  await expect(rowsIn(page).nth(1)).toContainText('3 columns');
  await expect(page.getByRole('heading', { name: 'Row 2 columns' })).toBeVisible();

  await page.reload();
  const loginButton = page.getByRole('button', { name: 'Login' });
  if (await loginButton.isVisible()) await loginButton.click();
  await page.getByRole('button', { name: 'Layout', exact: true }).click();
  await expect(rowsIn(page)).toHaveCount(2);
});

test('the layout panel counts gadgets as they come and go', async ({ page }) => {
  await boardWithLayoutPanel(page);
  await expect(rowsIn(page).first()).toContainText('0 gadgets');

  await addGadget(page, 'Text');
  await page.getByRole('button', { name: 'Layout', exact: true }).click();
  await expect(rowsIn(page).first()).toContainText('1 gadget');

  // Closed first: on some hosts an open side panel covers the board.
  await page.getByRole('button', { name: 'Close board layouts panel' }).click();
  await page.getByRole('button', { name: 'Remove', exact: true }).click();
  await page.getByRole('dialog', { name: 'Remove Gadget' }).getByRole('button', { name: 'Remove' }).click();
  await expect(page.getByRole('button', { name: 'Configure', exact: true })).toHaveCount(0);
  await page.getByRole('button', { name: 'Layout', exact: true }).click();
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
  await page.getByRole('group', { name: 'Board width' }).getByRole('button', { name: 'Full' }).click();
  const layouts = {
    two_col_equal: 'Two equal columns',
    two_col_wide_narrow: 'Two columns, wide then narrow',
    three_col_equal: 'Three equal columns',
  };
  for (const [layout, label] of Object.entries(layouts)) {
    await page.getByRole('button', { name: label }).click();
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

test('each row takes its own width, or follows the board', async ({ page }) => {
  await boardWithLayoutPanel(page);
  await page.getByRole('button', { name: 'Add Row' }).click();
  await expect(rowsIn(page)).toHaveCount(2);

  const inset = (row: number) =>
    page.locator('.board-row').nth(row).evaluate((element) => Number.parseFloat(getComputedStyle(element).paddingLeft));
  const boardWidth = page.getByRole('group', { name: 'Board width' });
  const rowWidth = page.getByRole('group', { name: 'Row 2 width' });
  await expect(rowWidth.getByRole('button', { name: 'Board default' })).toHaveAttribute('aria-pressed', 'true');
  // The inset is a share of the board's width, which changes until the panel has finished sliding in.
  let normal = -1;
  await expect
    .poll(async () => {
      const before = normal;
      normal = await inset(0);
      return normal === before;
    }, { intervals: [250] })
    .toBe(true);

  // Only the selected row changes.
  await rowWidth.getByRole('button', { name: 'Narrow' }).click();
  await expect(rowsIn(page).nth(1)).toContainText('Narrow');
  await expect.poll(() => inset(1)).toBeGreaterThan(normal);
  expect(await inset(0)).toBe(normal);

  // The board's width moves the rows that follow it, and not the one with its own.
  const narrow = await inset(1);
  await boardWidth.getByRole('button', { name: 'Full' }).click();
  await expect.poll(() => inset(0)).toBeLessThan(normal);
  expect(await inset(1)).toBe(narrow);

  // It is saved with the board, and can be given back.
  await page.reload();
  const loginButton = page.getByRole('button', { name: 'Login' });
  if (await loginButton.isVisible()) await loginButton.click();
  await page.getByRole('button', { name: 'Layout', exact: true }).click();
  await expect(rowsIn(page).nth(1)).toContainText('Narrow');
  await expect(rowsIn(page).nth(0)).not.toContainText('Narrow');
  await rowsIn(page).nth(1).click();
  await rowWidth.getByRole('button', { name: 'Board default' }).click();
  await expect(rowsIn(page).nth(1)).not.toContainText('Narrow');
  await expect.poll(() => inset(1)).toBe(await inset(0));
});

test('layouts changed one after another leave every gadget in view (INC-11g)', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Quick changes');
  await addGadget(page, 'Text');
  await page.waitForTimeout(1100); // a second add within a second is ignored
  await addGadget(page, 'Text');
  const gadgets = page.getByRole('button', { name: 'Configure', exact: true });
  await expect(gadgets).toHaveCount(2);

  await page.getByRole('button', { name: 'Layout', exact: true }).click();
  const layouts = page.getByRole('group', { name: 'Row 1 columns' }).getByRole('button');
  // Each click lands while the gadgets still move from the one before.
  for (const layout of await layouts.all()) await layout.click();

  /** How visible each gadget is, counting every element around it, once nothing moves. */
  const opacities = () =>
    gadgets.evaluateAll((buttons) =>
      buttons.map((button) => {
        let opacity = 1;
        for (let at: Element | null = button; at; at = at.parentElement) opacity *= Number(getComputedStyle(at).opacity);
        return opacity;
      })
    );
  await page.waitForTimeout(1500);
  expect(await opacities()).toEqual([1, 1]);
  const [first, second] = await Promise.all([gadgets.nth(0).boundingBox(), gadgets.nth(1).boundingBox()]);
  expect(Math.abs(first!.x - second!.x) + Math.abs(first!.y - second!.y)).toBeGreaterThan(40);
});
