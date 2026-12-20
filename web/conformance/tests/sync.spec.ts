import { expect, test } from '@playwright/test';
import { browserOn, FakeBoardServer, serveBoards, syncStatus, titlesOn } from '../support/board-server-stub';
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
  const logs: string[] = [];
  page.on('console', (message) => logs.push(`${message.type()}: ${message.text()}`));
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
  try {
    await expect(page.getByRole('navigation')).toContainText('Budget 2027');
  } catch (error) {
    // TEMPORARY diagnostics for the Angular host (INC-01d4b); removed before merge.
    console.log('CONSOLE:\n' + logs.join('\n'));
    console.log('LOCAL:', await page.evaluate(async () => {
      const db = await new Promise<IDBDatabase>((resolve) => { const r = indexedDB.open('armature-boards'); r.onsuccess = () => resolve(r.result); });
      const names = [...db.objectStoreNames];
      const out: Record<string, unknown> = { names };
      for (const name of names) {
        out[name] = await new Promise((resolve) => { const r = db.transaction(name).objectStore(name).getAll(); r.onsuccess = () => resolve(r.result); });
      }
      return JSON.stringify(out).slice(0, 3000);
    }));
    console.log('NAV:', await page.getByRole('navigation').innerHTML());
    throw error;
  }
});

test('@sync a backend that asks for sign in is offered on the login page', async ({ page }) => {
  const server = new FakeBoardServer();
  server.signedOut = true;
  await serveBoards(page.context(), server);
  await page.goto('/');
  await expect(page.getByRole('button', { name: 'Sign in' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Login' })).toHaveCount(0);
});
