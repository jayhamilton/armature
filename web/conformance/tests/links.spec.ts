import { expect, test } from '@playwright/test';
import { browserOn, FakeBoardServer, syncStatus, titlesOn } from '../support/board-server-stub';
import { createBoard } from '../support/host';

/**
 * INC-02c2: a host shows a board's lifecycle actions only when the board's links offer them, and
 * makes the board read only when they offer no `configure`. The server here is core's fake, which
 * sends links and accepts transitions as the backend does since INC-02a.
 */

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

  await expect(page.getByRole('status', { name: 'Board state' })).toHaveText('Draft');
  await expect(page.getByRole('button', { name: 'Lock board' })).toHaveCount(0);

  await page.getByRole('button', { name: 'Publish board' }).click();
  await expect(page.getByRole('status', { name: 'Board state' })).toHaveText('Published');
  await expect.poll(() => boardIn(server, 'Quarterly review').state).toBe('PUBLISHED');

  await page.getByRole('button', { name: 'Lock board' }).click();
  await expect(page.getByRole('status', { name: 'Board state' })).toHaveText('Locked');
  await expect.poll(() => boardIn(server, 'Quarterly review').state).toBe('LOCKED');
  await expect(page.getByRole('button', { name: 'Unlock board' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Gadget library', exact: true })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Board layout', exact: true })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Pause editing' })).toHaveCount(0);

  await page.getByRole('button', { name: 'Unlock board' }).click();
  await expect(page.getByRole('status', { name: 'Board state' })).toHaveText('Published');
  await expect(page.getByRole('button', { name: 'Gadget library', exact: true })).toBeVisible();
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
  await expect(page.getByRole('button', { name: 'Archive board' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Lock board' })).toHaveCount(0);
});

test('@links pausing editing is this screen only: the board on the server does not change', async ({ browser }) => {
  const server = new FakeBoardServer();
  server.offersLinks = true;
  const page = await browserOn(browser, server, baseURL());
  await createBoard(page, 'Sketches');
  await expect(syncStatus(page)).toContainText('Synced');

  await page.getByRole('button', { name: 'Pause editing' }).click();
  await expect(page.getByRole('button', { name: 'Resume editing' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Gadget library', exact: true })).toHaveCount(0);
  expect(boardIn(server, 'Sketches').state).toBe('DRAFT');

  await page.getByRole('button', { name: 'Resume editing' }).click();
  await expect(page.getByRole('button', { name: 'Gadget library', exact: true })).toBeVisible();
});
