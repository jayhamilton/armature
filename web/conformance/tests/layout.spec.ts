import { expect, test, type Page } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { addGadget, createBoard, login, reloadOnceStored } from '../support/host';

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

  await reloadOnceStored(page, ['0,0', '0,0,0']);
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
  for (const label of ['Two equal columns', 'Two thirds, then one third', 'Three equal columns', 'Four equal columns']) {
    await page.getByRole('button', { name: label }).click();
    // Wider than its container is what puts a horizontal scrollbar under the board.
    await expect
      .poll(() =>
        page.evaluate(() => [...document.querySelectorAll('.board-row')].filter((row) => row.scrollWidth > row.clientWidth + 1).length)
      )
      .toBe(0);
  }
});

test('every row follows the board width, and their columns line up (INC-12c)', async ({ page }) => {
  await boardWithLayoutPanel(page);
  const columnsOf = (row: number) => page.getByRole('group', { name: `Row ${row} columns` });
  for (const row of [2, 3]) {
    await page.getByRole('button', { name: 'Add Row' }).click();
    await expect(rowsIn(page)).toHaveCount(row);
  }
  for (const [index, label] of ['One column', 'Two thirds, then one third', 'Three equal columns'].entries()) {
    await rowsIn(page).nth(index).click();
    await columnsOf(index + 1).getByRole('button', { name: label }).click();
    await expect(columnsOf(index + 1).getByRole('button', { name: label })).toHaveAttribute('aria-pressed', 'true');
  }

  /** The left and right edge of every column, row by row, once nothing moves. */
  const edges = async () => {
    let last = '';
    await expect
      .poll(async () => {
        const before = last;
        last = JSON.stringify(
          await page.locator('.board-row').evaluateAll((rows) =>
            rows.map((row) =>
              [...row.children].map((column) => {
                const { left, right } = column.getBoundingClientRect();
                return { left, right };
              })
            )
          )
        );
        return last === before;
      }, { intervals: [300] })
      .toBe(true);
    return JSON.parse(last) as { left: number; right: number }[][];
  };

  const widths: number[] = [];
  for (const width of ['Full', 'Normal', 'Narrow']) {
    await page.getByRole('group', { name: 'Board width' }).getByRole('button', { name: width }).click();
    const [one, twoThirds, three] = await edges();
    // A gadget over the whole board, and one over two of the three columns below it.
    expect(one![0]!.left).toBeCloseTo(three![0]!.left, 0);
    expect(one![0]!.right).toBeCloseTo(three![2]!.right, 0);
    expect(twoThirds![0]!.left).toBeCloseTo(three![0]!.left, 0);
    expect(twoThirds![0]!.right).toBeCloseTo(three![1]!.right, 0);
    expect(twoThirds![1]!.left).toBeCloseTo(three![2]!.left, 0);
    widths.push(one![0]!.right - one![0]!.left);
  }
  expect(widths[0]).toBeGreaterThan(widths[1]!);
  expect(widths[1]).toBeGreaterThan(widths[2]!);

  // The width is the board's alone.
  await expect(page.getByRole('group', { name: /^Row \d width$/ })).toHaveCount(0);
});

test('layouts changed one after another leave every gadget in view (INC-11g)', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Quick changes');
  await addGadget(page, 'Text');
  await page.waitForTimeout(1100); // a second add within a second is ignored
  await addGadget(page, 'Text');
  // The button that is always seen; the others appear when a gadget is pointed at.
  const gadgets = page.getByRole('button', { name: 'Move Text', exact: true });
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
