import { expect, test, type Locator, type Page } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { addGadget, createBoard, login, reloadOnceStored } from '../support/host';

/**
 * INC-12a: dragging a gadget shows what is dragged (a ghost under the pointer), which column takes it (the only
 * one marked), and where in it (a slot the size of the gadget). It lands where the slot is. INC-12b: the keyboard
 * moves it too, and Escape cancels either way.
 */

const ghost = (page: Page) => page.getByTestId('gadget-ghost');
const slot = (page: Page) => page.getByTestId('gadget-drop-slot');
const target = (page: Page) => page.locator('[data-drop-target]');

/** A gadget's own title on the board; the library lists the same name, and so does the ghost. */
const title = (page: Page, name: string) => page.locator('.board-row').getByText(name, { exact: true });

async function boardWith(page: Page, ...gadgets: string[]): Promise<void> {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Dragging');
  for (const [index, gadget] of gadgets.entries()) {
    if (index > 0) await page.waitForTimeout(1100); // a second add within a second is ignored
    await addGadget(page, gadget);
    await expect(page.getByRole('button', { name: 'Configure', exact: true })).toHaveCount(index + 1);
  }
  // The library slides away and the gadgets fade in; positions read before that are not where they stay.
  // Hovering first brings the board back into view, which reaching into the sliding library may have scrolled away.
  await title(page, gadgets[0]!).hover();
  let last = '';
  await expect
    .poll(async () => {
      const before = last;
      last = JSON.stringify(await Promise.all(gadgets.map((name) => title(page, name).boundingBox())));
      return last === before;
    }, { intervals: [400] })
    .toBe(true);
}

/** Presses on the gadget's title and moves far enough to pick it up. */
async function pickUp(page: Page, gadget: Locator): Promise<void> {
  await gadget.hover(); // waits until the board has stopped moving
  const box = (await gadget.boundingBox())!;
  await page.mouse.down();
  await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2 + 20, { steps: 5 });
  await expect(ghost(page)).toBeVisible();
}

const box = async (locator: Locator) => (await locator.boundingBox())!;

test('a dragged gadget has a ghost, and one column shows where it lands', async ({ page }) => {
  await boardWith(page, 'Statistic', 'Text');
  const statistic = await box(title(page, 'Statistic'));
  const text = await box(title(page, 'Text'));
  expect(text.x).toBeGreaterThan(statistic.x + 100); // side by side, one in each column

  await pickUp(page, title(page, 'Statistic'));
  await expect(ghost(page)).toContainText('Statistic');
  await expect(target(page)).toHaveCount(1);
  const from = await box(target(page));

  // Over the other gadget, not the empty part of its column, which used to show nothing.
  await page.mouse.move(text.x + 20, text.y + 10, { steps: 12 });
  await expect(target(page)).toHaveCount(1);
  await expect.poll(async () => (await box(target(page))).x).toBeGreaterThan(from.x + 100);
  const over = await box(slot(page));
  const column = await box(target(page));
  expect(over.x).toBeGreaterThanOrEqual(column.x);
  expect(over.x + over.width).toBeLessThanOrEqual(column.x + column.width + 1);
  const picture = await box(ghost(page));
  expect(text.x + 20).toBeGreaterThan(picture.x);
  expect(text.x + 20).toBeLessThan(picture.x + picture.width);

  await page.mouse.up();
  await expect(ghost(page)).toHaveCount(0);
  await expect(slot(page)).toHaveCount(0);
  await expect(target(page)).toHaveCount(0);
  await expect.poll(async () => (await box(title(page, 'Statistic'))).x).toBeCloseTo(text.x, 0);

  // It is saved there.
  await reloadOnceStored(page, ['0,2']);
  const loginButton = page.getByRole('button', { name: 'Login' });
  if (await loginButton.isVisible()) await loginButton.click();
  await expect.poll(async () => (await box(title(page, 'Statistic'))).x).toBeCloseTo(text.x, 0);
});

test('a gadget dropped past the one below it changes places with it', async ({ page }) => {
  await boardWith(page, 'Statistic', 'Text', 'Number Card'); // the third goes under the first
  const above = await box(title(page, 'Statistic'));
  const below = await box(title(page, 'Number Card'));
  expect(Math.abs(above.x - below.x)).toBeLessThan(20);
  expect(below.y).toBeGreaterThan(above.y);

  await pickUp(page, title(page, 'Statistic'));
  const start = await box(slot(page));
  await page.mouse.move(below.x + 20, below.y + 100, { steps: 15 });
  await expect.poll(async () => (await box(slot(page))).y).toBeGreaterThan(start.y + 50);
  await page.mouse.up();

  await expect(ghost(page)).toHaveCount(0);
  await expect
    .poll(async () => (await box(title(page, 'Statistic'))).y - (await box(title(page, 'Number Card'))).y)
    .toBeGreaterThan(50);
});

test('a gadget let go where it was stays there', async ({ page }) => {
  await boardWith(page, 'Statistic');
  const before = await box(title(page, 'Statistic'));
  await pickUp(page, title(page, 'Statistic'));
  await page.mouse.up();
  await expect(ghost(page)).toHaveCount(0);
  await expect.poll(async () => await box(title(page, 'Statistic'))).toEqual(before);
});

test('Escape cancels a drag, wherever the ghost is', async ({ page }) => {
  await boardWith(page, 'Statistic', 'Text');
  const before = await box(title(page, 'Statistic'));
  const text = await box(title(page, 'Text'));
  await pickUp(page, title(page, 'Statistic'));
  await page.mouse.move(text.x + 20, text.y + 10, { steps: 12 });
  await expect.poll(async () => (await box(target(page))).x).toBeGreaterThan(before.x + 100);

  await page.keyboard.press('Escape');
  await expect(ghost(page)).toHaveCount(0);
  await expect(target(page)).toHaveCount(0);
  await page.mouse.up();
  await expect.poll(async () => await box(title(page, 'Statistic'))).toEqual(before);
  expect(await box(title(page, 'Text'))).toEqual(text);

  // Cancelling one drag does not cancel the next.
  await pickUp(page, title(page, 'Statistic'));
  await page.mouse.move(text.x + 20, text.y + 10, { steps: 12 });
  await expect.poll(async () => (await box(target(page))).x).toBeGreaterThan(before.x + 100);
  await page.mouse.up();
  await expect(ghost(page)).toHaveCount(0);
  await expect.poll(async () => (await box(title(page, 'Statistic'))).x).toBeCloseTo(text.x, 0);
});

test('the keyboard moves a gadget, says where it is, and keeps the focus on it', async ({ page }) => {
  await boardWith(page, 'Statistic', 'Text');
  const before = await box(title(page, 'Statistic'));
  const text = await box(title(page, 'Text'));
  const move = page.getByRole('button', { name: 'Move Statistic' });
  const message = page.getByTestId('gadget-move-message');
  await expect(move).toHaveAccessibleDescription(/space or enter to pick up/i);

  await move.focus();
  await page.keyboard.press('Space');
  await expect(move).toHaveAttribute('aria-pressed', 'true');
  await expect(message).toContainText('row 1, column 1, place 1 of 1');
  await page.keyboard.press('ArrowRight');
  await expect(message).toContainText('row 1, column 2, place 1 of 2');
  await expect(target(page)).toHaveCount(1);
  await expect(slot(page)).toBeVisible();
  await page.keyboard.press('ArrowDown');
  await expect(message).toContainText('row 1, column 2, place 2 of 2');

  // Escape leaves it where it was.
  await page.keyboard.press('Escape');
  await expect(slot(page)).toHaveCount(0);
  await expect(target(page)).toHaveCount(0);
  await expect(move).toHaveAttribute('aria-pressed', 'false');
  await expect(move).toBeFocused();
  expect((await box(title(page, 'Statistic'))).x).toBeCloseTo(before.x, 0);

  await page.keyboard.press('Enter');
  await page.keyboard.press('ArrowRight');
  await page.keyboard.press('ArrowDown');
  await page.keyboard.press('Enter');
  await expect(message).toContainText('Dropped in row 1, column 2, place 2 of 2');
  await expect.poll(async () => (await box(title(page, 'Statistic'))).x).toBeCloseTo(text.x, 0);
  expect((await box(title(page, 'Statistic'))).y).toBeGreaterThan(text.y + 50);
  await expect(move).toBeFocused();

  // It is saved there.
  await reloadOnceStored(page, ['0,2']);
  const loginButton = page.getByRole('button', { name: 'Login' });
  if (await loginButton.isVisible()) await loginButton.click();
  await expect.poll(async () => (await box(title(page, 'Statistic'))).x).toBeCloseTo(text.x, 0);
});

test('leaving the move button cancels a move from the keyboard', async ({ page }) => {
  await boardWith(page, 'Statistic');
  await page.getByRole('button', { name: 'Move Statistic' }).focus();
  await page.keyboard.press('Space');
  await page.keyboard.press('ArrowRight');
  await expect(slot(page)).toBeVisible();
  await page.keyboard.press('Tab');
  await expect(slot(page)).toHaveCount(0);
  await expect(target(page)).toHaveCount(0);
});

test('Tab does not reach into a closed panel, which would pull the board aside', async ({ page }) => {
  await boardWith(page, 'Statistic');
  const before = await box(title(page, 'Statistic'));
  await page.getByRole('button', { name: 'Move Statistic' }).focus();
  for (let i = 0; i < 12; i++) {
    await page.keyboard.press('Tab');
    const shown = await page.evaluate(() => {
      const at = document.activeElement!.getBoundingClientRect();
      return at.width > 0 && at.left >= 0 && at.right <= window.innerWidth;
    });
    expect(shown, `after Tab ${i + 1}`).toBe(true);
  }
  expect((await box(title(page, 'Statistic'))).x).toBeCloseTo(before.x, 0);
});
