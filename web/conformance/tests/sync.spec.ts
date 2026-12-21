import { expect, test } from '@playwright/test';
import { browserOn, FakeBoardServer, serveBoards, syncStatus, titlesOn } from '../support/board-server-stub';
import { stubAgentChat } from '../support/agent-stub';
import { addGadget, createBoard } from '../support/host';

/**
 * INC-01d3: a host signed in to the backend keeps working on its local copy and syncs it in the
 * background. The board resources are core's in memory fake, shared by the browsers in a scenario.
 * Tagged @sync: the Angular host joins in INC-01d4 (until then run it with --grep-invert @sync).
 */

const baseURL = () => test.info().project.use.baseURL!;

test('@sync a board created in one browser appears in another', async ({ browser }) => {
  const server = new FakeBoardServer();
  const laptop = await browserOn(browser, server, baseURL());
  await createBoard(laptop, 'Shared plans');
  await expect.poll(() => titlesOn(server)).toContain('Shared plans');
  await expect(syncStatus(laptop)).toContainText('Synced');

  const phone = await browserOn(browser, server, baseURL());
  await expect(phone.getByRole('navigation')).toContainText('Shared plans');
});

test('@sync edits made offline wait, then sync when the connection is back', async ({ browser }) => {
  const server = new FakeBoardServer();
  const page = await browserOn(browser, server, baseURL());
  await expect(syncStatus(page)).toContainText('Synced');

  server.offline = true;
  await page.context().setOffline(true);
  await createBoard(page, 'Made offline');
  await expect(syncStatus(page)).toContainText('Offline');
  await expect(page.getByRole('navigation')).toContainText('Made offline');
  expect(titlesOn(server)).not.toContain('Made offline');

  server.offline = false;
  await page.context().setOffline(false);
  await expect.poll(() => titlesOn(server)).toContain('Made offline');
  await expect(syncStatus(page)).toContainText('Synced');
});

test('@sync a board changed elsewhere is a conflict the person resolves by reapplying', async ({ browser }) => {
  const server = new FakeBoardServer();
  const page = await browserOn(browser, server, baseURL());
  await createBoard(page, 'Budget');
  await expect.poll(() => titlesOn(server)).toContain('Budget');
  await expect(syncStatus(page)).toContainText('Synced');

  const [boardId] = [...server.boards.keys()];
  server.changeElsewhere(boardId!, 'Budget 2027');
  await addGadget(page, 'Text');
  await expect(syncStatus(page)).toContainText('Sync conflict');

  await syncStatus(page).getByRole('button').click();
  const dialog = page.getByRole('dialog');
  await expect(dialog).toContainText('Board: Budget');
  await expect(dialog.getByRole('button', { name: 'Load the current version' })).toBeVisible();
  await expect(dialog.getByRole('button', { name: 'Read about this' })).toBeVisible();
  await dialog.getByRole('button', { name: 'Reapply my changes' }).click();

  await expect(syncStatus(page)).toContainText('Synced');
  await expect.poll(() => server.boards.get(boardId!)!.gadgets.length).toBe(1);
  expect(server.boards.get(boardId!)!.board.title).toBe('Budget 2027');
  await expect(page.getByRole('navigation')).toContainText('Budget 2027');
});

test('@sync a backend that asks for sign in is offered on the login page', async ({ page }) => {
  const server = new FakeBoardServer();
  server.signedOut = true;
  await serveBoards(page.context(), server);
  await page.goto('/');
  await expect(page.getByRole('button', { name: 'Sign in' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Login' })).toHaveCount(0);
});

test('@sync Ask the assistant hands the problem to the assistant panel', async ({ browser }) => {
  const server = new FakeBoardServer();
  const page = await browserOn(browser, server, baseURL());
  const requests = await stubAgentChat(page, 'reply-text');
  await createBoard(page, 'Budget');
  await expect.poll(() => titlesOn(server)).toContain('Budget');

  const [boardId] = [...server.boards.keys()];
  server.changeElsewhere(boardId!, 'Budget 2027');
  await addGadget(page, 'Text');
  await expect(syncStatus(page)).toContainText('Sync conflict');

  await syncStatus(page).getByRole('button').click();
  await page.getByRole('dialog').getByRole('button', { name: 'Ask the assistant' }).click();

  await expect(page.getByRole('dialog')).toBeHidden();
  await expect(page.getByText('I can build boards, add gadgets, and explain the current view.', { exact: true })).toBeVisible();
  expect(requests[0]?.message).toContain('I got this problem with Board: Budget');
  expect(requests[0]?.message).toContain('What does it mean, and what can I do about it?');
});
