import { expect, test, type Browser, type Page } from '@playwright/test';
import { syncStatus } from '../support/board-server-stub';
import { createBoard } from '../support/host';

/**
 * INC-01d3, end to end against the real backend: the host signs in through the backend for frontend
 * (Armature's own issuer and its sign in form), and a board made in one browser reaches the server and
 * another browser. Runs only where a backend is up, in the "Sign in end to end" workflow, which sets
 * ARMATURE_E2E_BACKEND; the rest of the suite never needs one.
 */

test.skip(!process.env.ARMATURE_E2E_BACKEND, 'needs a running backend (ARMATURE_E2E_BACKEND)');

const PASSWORD = process.env.ARMATURE_DEMO_PASSWORD ?? 'armature-demo';

async function signedIn(browser: Browser, email: string): Promise<Page> {
  const context = await browser.newContext({ baseURL: test.info().project.use.baseURL, viewport: { width: 1400, height: 900 } });
  const page = await context.newPage();
  await page.goto('/');
  await page.getByRole('button', { name: 'Sign in' }).click();
  // Armature's issuer: its own page on the backend's address.
  await page.getByLabel('Username').fill(email);
  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('button', { name: 'Settings', exact: true })).toBeVisible();
  return page;
}

test('a person signs in through the backend, and their board reaches another browser', async ({ browser }) => {
  const title = `Signed in ${Date.now()}`;
  const laptop = await signedIn(browser, 'alice@example.com');
  await createBoard(laptop, title);

  await expect
    .poll(async () => {
      const boards = (await (await laptop.request.get('/board', { headers: { Accept: 'application/json' } })).json()) as { title: string }[];
      return boards.map((board) => board.title);
    })
    .toContain(title);
  await expect(syncStatus(laptop)).toContainText('Synced');

  const phone = await signedIn(browser, 'alice@example.com');
  await expect(phone.getByRole('navigation')).toContainText(title);
});
