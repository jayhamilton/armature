import { expect, type Browser, type BrowserContext, type Locator, type Page } from '@playwright/test';
// The same in memory board resources core's sync engine is tested against (built by `npm run build`
// in web/packages/core, as CI does before this suite runs).
import { FakeBoardServer } from '../../packages/core/dist/boards/fake-board-server.test-support.js';

export { FakeBoardServer };

/**
 * The board resources a host reaches on its own address, through its dev server's proxy (INC-01d3), and the
 * members and role assignments the Share dialog reads (SPEC-SHARE-01).
 */
const BOARD_PATHS = /^\/(board|gadgetInstance|user|roleAssignment)(\/|$)/;

/**
 * Answers a browser context's board resource requests from `server`, so a scenario can run two
 * browsers against one shared backend. While `server.offline` is true, requests fail as a lost network
 * does. Signing in is implied: the server answers as a signed in session would.
 */
export async function serveBoards(context: BrowserContext, server: FakeBoardServer): Promise<void> {
  await context.route(
    (url) => BOARD_PATHS.test(url.pathname),
    async (route) => {
      const request = route.request();
      if (server.offline) return route.abort('internetdisconnected');
      const ifMatch = request.headers()['if-match'];
      const response = await server.fetch(request.url(), {
        method: request.method(),
        headers: ifMatch ? { 'If-Match': ifMatch } : {},
        ...(request.postData() ? { body: request.postData()! } : {}),
      });
      await route.fulfill({
        status: response.status,
        headers: Object.fromEntries(response.headers.entries()),
        body: await response.text(),
      });
    }
  );
}

/** A new browser (its own context, so its own IndexedDB) signed in to `server`, showing the boards. */
export async function browserOn(browser: Browser, server: FakeBoardServer, baseURL: string): Promise<Page> {
  const context = await browser.newContext({ baseURL, viewport: { width: 1400, height: 900 } });
  await serveBoards(context, server);
  const page = await context.newPage();
  await page.goto('/');
  await expect(page.getByRole('button', { name: 'Settings', exact: true })).toBeVisible();
  return page;
}

/** The sync status indicator in the toolbar. */
export function syncStatus(page: Page): Locator {
  return page.getByRole('status', { name: 'Sync status' });
}

/** The titles of the boards the server holds now. */
export function titlesOn(server: FakeBoardServer): string[] {
  return [...server.boards.values()].map((copy) => copy.board.title);
}
