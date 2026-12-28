import { expect, test, type Page } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { browserOn, FakeBoardServer, titlesOn } from '../support/board-server-stub';
import { addGadget, createBoard, login } from '../support/host';

const card = (page: Page, title: string) => page.locator('.gadget-card', { has: page.getByRole('heading', { name: title, exact: true }) });

/** Where the card is in every frame from now on, until `positions()` is read. */
async function watch(page: Page, title: string): Promise<() => Promise<number[]>> {
  await card(page, title).evaluate((_, name) => {
    const seen: number[] = [];
    Object.assign(window, { seen, watching: true });
    const step = () => {
      const heading = [...document.querySelectorAll('.gadget-title')].find((element) => element.textContent?.trim() === name);
      if (heading) seen.push(Math.round(heading.closest('.gadget-card')!.getBoundingClientRect().width));
      if ((window as unknown as { watching: boolean }).watching) requestAnimationFrame(step);
    };
    step();
  }, title);
  return () =>
    page.evaluate(() => {
      Object.assign(window, { watching: false });
      return [...new Set((window as unknown as { seen: number[] }).seen)];
    });
}

async function boardWith(page: Page, ...gadgets: string[]): Promise<void> {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Shop');
  for (const [index, gadget] of gadgets.entries()) {
    if (index > 0) await page.waitForTimeout(1100); // a second add within a second is ignored
    await addGadget(page, gadget);
  }
}

test('gadgets move to their new places when the layout changes (INC-16c)', async ({ page }) => {
  await boardWith(page, 'Bar Chart');
  await page.getByRole('button', { name: 'Layout', exact: true }).click();
  await page.waitForTimeout(600);
  const widths = await watch(page, 'Bar Chart');
  const layouts = page.getByRole('group', { name: 'Row 1 columns' });
  await layouts.getByRole('button', { name: 'One column' }).click();
  await page.waitForTimeout(900);
  expect((await widths()).length).toBeGreaterThan(4);
});

/** Moves a gadget with the keyboard. */
async function move(page: Page, title: string, ...keys: string[]): Promise<void> {
  const button = page.getByRole('button', { name: `Move ${title}`, exact: true });
  await button.press('Space');
  for (const key of keys) await page.keyboard.press(key);
  await page.keyboard.press('Space');
  await page.waitForTimeout(500);
}

test('a gadget in a row below goes straight to its new place, in sight all the way (INC-16c)', async ({ page }) => {
  await boardWith(page, 'Bar Chart', 'Pie Chart', 'Statistic');
  await page.getByRole('button', { name: 'Layout', exact: true }).click();
  await page.getByRole('button', { name: 'Add Row' }).click();
  await page.waitForTimeout(700);
  await move(page, 'Statistic', 'ArrowDown', 'ArrowDown', 'ArrowDown');
  await move(page, 'Pie Chart', 'ArrowRight');
  const top = async (title: string) => Math.round((await card(page, title).boundingBox())!.y);
  const start = await top('Statistic');
  expect(start).toBeGreaterThan((await top('Bar Chart')) + 200);
  expect(await top('Pie Chart')).toBe(await top('Bar Chart'));

  await page.evaluate((from) => {
    const frames: { top: number; seen: boolean }[] = [];
    Object.assign(window, { frames });
    let still = 0;
    // Until it has moved and then stood still for a while, however long the clicks below take.
    const step = () => {
      const title = [...document.querySelectorAll('.gadget-title')].find((element) => element.textContent?.trim() === 'Statistic');
      const box = title?.closest('.gadget-card')?.getBoundingClientRect();
      if (box) {
        const at = { x: box.left + 10, y: Math.min(box.bottom, innerHeight) - 4 };
        const top = Math.round(box.top);
        still = top !== from && top === frames.at(-1)?.top ? still + 1 : 0;
        frames.push({ top, seen: at.y < box.top || !!document.elementFromPoint(at.x, at.y)?.closest('.gadget-card') });
      }
      if (still < 30) requestAnimationFrame(step);
      else Object.assign(window, { settled: true });
    };
    step();
  }, start);
  await page.getByText(/^Row 1/).first().click();
  await page.getByRole('group', { name: 'Row 1 columns' }).getByRole('button', { name: 'One column' }).click();
  await page.waitForFunction(() => (window as unknown as { settled?: boolean }).settled);
  const frames = await page.evaluate(() => (window as unknown as { frames: { top: number; seen: boolean }[] }).frames);
  const end = frames.at(-1)!.top;
  expect(end).toBeGreaterThan(start + 200); // the first row grew
  expect(new Set(frames.map((frame) => frame.top)).size).toBeGreaterThan(5);
  expect(frames.filter((frame) => !frame.seen)).toEqual([]);
  // It glides nearly all the way, rather than jumping the last part.
  expect(frames.some(({ top }) => top > start + (end - start) * 0.8 && top < end - 1)).toBe(true);
  frames.reduce((before, frame) => {
    expect(frame.top).toBeGreaterThanOrEqual(before.top - 1); // never back up
    return frame;
  });
});

test('with less motion asked for, a new layout is there at once (INC-16c)', async ({ page }) => {
  await page.emulateMedia({ reducedMotion: 'reduce' });
  await boardWith(page, 'Bar Chart');
  await page.getByRole('button', { name: 'Layout', exact: true }).click();
  await page.waitForTimeout(600);
  const widths = await watch(page, 'Bar Chart');
  await page.getByRole('group', { name: 'Row 1 columns' }).getByRole('button', { name: 'One column' }).click();
  await page.waitForTimeout(900);
  expect((await widths()).length).toBeLessThanOrEqual(2);
});

test('pointing at a day on one chart reads it on the others (INC-16c)', async ({ page }) => {
  await boardWith(page, 'Line Chart', 'Area Chart');
  await page.waitForTimeout(900);
  const [line, area] = [card(page, 'Line Chart'), card(page, 'Area Chart')];
  const box = (await line.locator('canvas').boundingBox())!;
  await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
  await expect(area.locator('.gadget-reading')).toHaveText(/^Wed \d+/);
  await expect(line.locator('.gadget-reading')).toBeEmpty(); // it has its own tooltip
  await page.mouse.move(2, 2);
  await expect(area.locator('.gadget-reading')).toBeEmpty();
});

test('a gadget opens full size and goes back to its place (INC-16c)', async ({ page }) => {
  await boardWith(page, 'Bar Chart', 'Text');
  await page.waitForTimeout(600);
  const chart = card(page, 'Bar Chart');
  const [before, other] = [await chart.boundingBox(), await card(page, 'Text').boundingBox()];
  const open = page.getByRole('button', { name: 'Open Bar Chart full size' });
  await open.click();
  const dialog = page.getByRole('dialog', { name: 'Bar Chart' });
  await expect.poll(async () => (await dialog.boundingBox())!.width).toBeGreaterThan(page.viewportSize()!.width * 0.8);
  await expect.poll(async () => (await dialog.locator('canvas').boundingBox())!.height).toBeGreaterThan(400);
  expect(await card(page, 'Text').boundingBox()).toEqual(other); // the board does not close up behind it

  // It cannot be dragged there.
  const title = (await dialog.getByRole('heading').boundingBox())!;
  await page.mouse.move(title.x + 20, title.y + 8);
  await page.mouse.down();
  await page.mouse.move(title.x + 120, title.y + 90, { steps: 5 });
  await expect(page.getByTestId('gadget-ghost')).toHaveCount(0);
  await page.mouse.up();

  await page.keyboard.press('Escape');
  await expect(dialog).toHaveCount(0);
  await expect.poll(async () => await chart.boundingBox()).toEqual(before);
  await expect(open).toBeVisible();

  await open.click();
  await expect(dialog).toBeVisible();
  await page.waitForTimeout(600);
  await page.mouse.click(4, 300); // beside it
  await expect(dialog).toHaveCount(0);
});

test('full size with the keyboard alone (INC-16c)', async ({ page }) => {
  await boardWith(page, 'Bar Chart');
  const chart = card(page, 'Bar Chart');
  await chart.hover();
  await chart.getByRole('button', { name: 'Open Bar Chart full size' }).press('Enter');
  const dialog = page.getByRole('dialog', { name: 'Bar Chart' });
  await expect(dialog.getByRole('button', { name: 'Close Bar Chart' })).toBeFocused();
  await expect(dialog.getByRole('button', { name: 'Remove', exact: true })).toBeHidden();
  await page.keyboard.press('Enter');
  await expect(dialog).toHaveCount(0);
});

/** The titles of the gadgets that light up from now on. */
async function lightsUp(page: Page): Promise<() => Promise<string[]>> {
  await page.evaluate(() => {
    const lit: string[] = [];
    Object.assign(window, { lit });
    new MutationObserver((changes) => {
      for (const node of changes.flatMap((change) => [...change.addedNodes])) {
        if (node instanceof HTMLElement && node.classList.contains('gadget-edge')) {
          lit.push(node.closest('.gadget-card')!.querySelector('.gadget-title')!.textContent!.trim());
        }
      }
    }).observe(document.body, { childList: true, subtree: true });
  });
  return () => page.evaluate(() => (window as unknown as { lit: string[] }).lit);
}

test('@sync what changed on the board elsewhere moves to its place, and only what is new lights up (INC-16d)', async ({ browser }) => {
  const server = new FakeBoardServer();
  const mine = await browserOn(browser, server, test.info().project.use.baseURL!);
  await createBoard(mine, 'Shop');
  const ownChanges = await lightsUp(mine);
  await addGadget(mine, 'Bar Chart');
  await expect.poll(() => titlesOn(server)).toContain('Shop');
  await expect.poll(() => [...server.boards.values()][0]!.gadgets.length).toBe(1);

  const other = await browserOn(browser, server, test.info().project.use.baseURL!);
  await expect(card(other, 'Bar Chart')).toBeVisible();
  const lit = await lightsUp(other);
  const widths = await watch(other, 'Bar Chart');

  await mine.getByRole('button', { name: 'Layout', exact: true }).click();
  await mine.getByRole('group', { name: 'Row 1 columns' }).getByRole('button', { name: 'One column' }).click();
  await mine.waitForTimeout(1100); // a second add within a second is ignored
  await addGadget(mine, 'Statistic');
  await expect.poll(() => [...server.boards.values()][0]!.gadgets.length).toBe(2);
  await mine.waitForTimeout(1500); // both changes are on the server

  await other.evaluate(() => window.dispatchEvent(new Event('focus')));
  await expect(card(other, 'Statistic')).toBeVisible();
  await expect.poll(lit).toEqual(['Statistic']);
  await other.waitForTimeout(700);
  expect((await widths()).length).toBeGreaterThan(4);
  expect(await ownChanges()).toEqual([]); // a person's own change needs no pointing out
});
