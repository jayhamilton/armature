import { expect, test, type Locator, type Page } from '@playwright/test';
import { browserOn, FakeBoardServer, syncStatus, titlesOn } from '../support/board-server-stub';
import { addGadget, createBoard } from '../support/host';

/**
 * INC-02c2: a host shows a board's lifecycle actions only when the board's links offer them, and
 * makes the board read only when they offer no `configure`. The server here is core's fake, which
 * sends links and accepts transitions as the backend does since INC-02a.
 */

/** Opens the board's menu, for what has no button of its own beside the title (INC-11c). */
async function moreActions(page: Page): Promise<Locator> {
  await page.getByRole('button', { name: 'More board actions' }).click();
  return page.getByRole('menu');
}

const baseURL = () => test.info().project.use.baseURL!;

function boardIn(server: FakeBoardServer, title: string) {
  return [...server.boards.values()].find((copy) => copy.board.title === title)!.board;
}

test('@links a board is published and locked from its links, and a locked board cannot change', async ({ browser }) => {
  const server = new FakeBoardServer();
  server.offersLinks = true;
  const page = await browserOn(browser, server, baseURL());
  await createBoard(page, 'Quarterly review');
  await expect.poll(() => titlesOn(server)).toContain('Quarterly review');
  await expect(syncStatus(page)).toContainText('Synced');

  await addGadget(page, 'Statistic');
  const gadgetTitle = page.locator('.board-row').getByText('Statistic', { exact: true });
  await expect(gadgetTitle).toHaveCSS('cursor', 'move');

  await expect(page.getByRole('status', { name: 'Board state' })).toHaveText('Draft');
  const draftMenu = await moreActions(page);
  await expect(draftMenu.getByRole('menuitem')).toHaveText([/Pause editing/, /Share board/, /Discard draft/]);
  await page.keyboard.press('Escape');
  await expect(draftMenu).toHaveCount(0);

  await page.getByRole('button', { name: 'Publish board' }).click();
  await expect(page.getByRole('status', { name: 'Board state' })).toHaveText('Published');
  await expect.poll(() => boardIn(server, 'Quarterly review').state).toBe('PUBLISHED');

  await (await moreActions(page)).getByRole('menuitem', { name: 'Lock board' }).click();
  await expect(page.getByRole('status', { name: 'Board state' })).toHaveText('Locked');
  await expect.poll(() => boardIn(server, 'Quarterly review').state).toBe('LOCKED');
  await expect(page.getByRole('button', { name: 'Unlock board' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Add gadget', exact: true })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Layout', exact: true })).toHaveCount(0);
  // Its gadgets stay where they are, and the pointer does not say otherwise.
  await expect(gadgetTitle).not.toHaveCSS('cursor', 'move');
  // A locked board has nothing to pause, so the menu holds only sharing (SPEC-SHARE-01).
  const lockedMenu = await moreActions(page);
  await expect(lockedMenu.getByRole('menuitem')).toHaveText([/Share board/]);
  await page.keyboard.press('Escape');
  await expect(lockedMenu).toHaveCount(0);

  await page.getByRole('button', { name: 'Unlock board' }).click();
  await expect(page.getByRole('status', { name: 'Board state' })).toHaveText('Published');
  await expect(page.getByRole('button', { name: 'Add gadget', exact: true })).toBeVisible();
  await expect(gadgetTitle).toHaveCSS('cursor', 'move');
});

test('@links a board whose server offers no arm:lock shows no lock control', async ({ browser }) => {
  const server = new FakeBoardServer();
  server.offersLinks = true;
  server.withheld.add('arm:lock');
  const page = await browserOn(browser, server, baseURL());
  await createBoard(page, 'Team board');
  await expect(syncStatus(page)).toContainText('Synced');

  await page.getByRole('button', { name: 'Publish board' }).click();
  await expect(page.getByRole('status', { name: 'Board state' })).toHaveText('Published');
  await expect((await moreActions(page)).getByRole('menuitem')).toHaveText([/Pause editing/, /Share board/, /Archive board/]);
});

test('@links pausing editing is this screen only: the board on the server does not change', async ({ browser }) => {
  const server = new FakeBoardServer();
  server.offersLinks = true;
  const page = await browserOn(browser, server, baseURL());
  await createBoard(page, 'Sketches');
  await expect(syncStatus(page)).toContainText('Synced');

  await (await moreActions(page)).getByRole('menuitem', { name: 'Pause editing' }).click();
  await expect(page.getByRole('button', { name: 'Resume editing' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Add gadget', exact: true })).toHaveCount(0);
  expect(boardIn(server, 'Sketches').state).toBe('DRAFT');

  await page.getByRole('button', { name: 'Resume editing' }).click();
  await expect(page.getByRole('button', { name: 'Add gadget', exact: true })).toBeVisible();
});

for (const { start, item, title } of [
  { start: 'Draft', item: 'Discard draft', title: 'Discard draft' },
  { start: 'Published', item: 'Archive board', title: 'Archive board' },
]) {
  test(`@links ${item.toLowerCase()} asks first, and cancelling changes nothing`, async ({ browser }) => {
    const server = new FakeBoardServer();
    server.offersLinks = true;
    const page = await browserOn(browser, server, baseURL());
    await createBoard(page, 'Old plans');
    await expect(syncStatus(page)).toContainText('Synced');
    if (start === 'Published') await page.getByRole('button', { name: 'Publish board' }).click();
    const state = page.getByRole('status', { name: 'Board state' });
    await expect(state).toHaveText(start);

    await (await moreActions(page)).getByRole('menuitem', { name: item }).click();
    const dialog = page.getByRole('dialog', { name: title });
    await expect(dialog).toContainText('"Old plans"');
    await dialog.getByRole('button', { name: 'Cancel' }).click();
    await expect(dialog).toHaveCount(0);
    await expect(state).toHaveText(start);
    expect(boardIn(server, 'Old plans').state).toBe(start.toUpperCase());

    await (await moreActions(page)).getByRole('menuitem', { name: item }).click();
    await dialog.getByRole('button', { name: item.split(' ')[0], exact: true }).click();
    await expect(state).toHaveText('Archived');
    await expect.poll(() => boardIn(server, 'Old plans').state).toBe('ARCHIVED');
  });
}
