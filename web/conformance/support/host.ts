import { expect, type Locator, type Page } from '@playwright/test';

/**
 * Steps every scenario shares, written once against roles and accessible
 * names only. If a step only works on one host, the fix belongs in the
 * other host's markup, never in a host specific branch here.
 */

/** Signs in through the demo login (both hosts prefill admin/admin). */
export async function login(page: Page): Promise<void> {
  await page.goto('/');
  await page.getByRole('button', { name: 'Login' }).click();
  await expect(page.getByRole('button', { name: 'Settings', exact: true })).toBeVisible();
}

/** Opens Settings on the given tab. Returns the dialog. */
export async function openSettings(page: Page, tab: 'Application' | 'Boards' | 'Endpoints' | 'Datasets' | 'Capabilities'): Promise<Locator> {
  await page.getByRole('button', { name: 'Settings', exact: true }).click();
  const dialog = page.getByRole('dialog', { name: 'Configuration' });
  await dialog.getByRole('tab', { name: tab }).click();
  // Wait for the tab to finish switching: Angular animates the change, and
  // text typed into the incoming panel mid animation can be lost.
  await expect(dialog.getByRole('tab', { name: tab })).toHaveAttribute('aria-selected', 'true');
  await expect(dialog.getByRole('tabpanel', { name: tab })).toBeVisible();
  return dialog;
}

/** Creates a board from the Boards tab, optionally choosing its icon. */
export async function createBoard(page: Page, title: string, icon?: string): Promise<void> {
  const dialog = await openSettings(page, 'Boards');
  if (icon) {
    await dialog.getByRole('button', { name: 'Choose an icon' }).click();
    await page.getByRole('button', { name: icon, exact: true }).click();
    await expect(dialog.getByRole('button', { name: 'Choose an icon' })).toContainText(icon);
  }
  await dialog.getByRole('textbox', { name: 'Title' }).fill(title);
  await dialog.getByRole('button', { name: 'Add', exact: true }).click();
  await expect(dialog).toBeHidden();
}

/**
 * Adds a gadget from the library panel. The Angular library is virtualized
 * and keeps its scroll position between openings, so the wanted entry may
 * not be rendered until the list scrolls, in either direction.
 */
export async function addGadget(page: Page, name: string): Promise<void> {
  await page.getByRole('button', { name: 'Add gadget', exact: true }).click();
  const entry = page.getByRole('button', { name: `Add ${name}`, exact: true });
  // Over the list, once the panel has slid in, and beside the entries' buttons: a button's tooltip can open under
  // the pointer and take the wheel.
  const close = page.getByRole('button', { name: 'Close gadget library panel' });
  await expect(close).toBeInViewport({ ratio: 1 });
  let corner = (await close.boundingBox())!;
  await expect
    .poll(async () => {
      const before = corner.x;
      corner = (await close.boundingBox())!;
      return corner.x === before;
    }, { intervals: [100] })
    .toBe(true);
  await page.mouse.move(corner.x - 150, corner.y + 300);
  for (const deltaY of [200, -200]) {
    for (let i = 0; i < 20 && (await entry.count()) === 0; i++) {
      await page.mouse.wheel(0, deltaY);
      // The list draws what it scrolled to a moment later; scrolling on at once can pass the entry unseen.
      await page.waitForTimeout(100);
    }
  }
  await entry.click();
  await close.click();
  await expect(close).toBeHidden(); // slid away: the board is as wide as it stays
}

/** Opens the configuration panel of the only gadget on the board. Returns the panel's tab panel. */
export async function configureGadget(page: Page): Promise<Locator> {
  await page.getByRole('button', { name: 'Configure', exact: true }).click();
  const panel = page.getByRole('tabpanel', { name: 'Configuration' });
  await expect(panel).toBeVisible();
  return panel;
}

/** Saves the open gadget configuration. */
export async function saveConfiguration(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Save', exact: true }).click();
}

/** Closes the gadget configuration panel. */
export async function closeConfiguration(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Close configuration panel' }).click();
  await expect(page.getByRole('tabpanel', { name: 'Configuration' })).toBeHidden();
}

/** Opens the assistant panel if it is closed, sends a message, and waits for the reply to land. */
export async function askAssistant(page: Page, message: string): Promise<void> {
  const open = page.getByRole('button', { name: 'Open assistant' });
  if (await open.isVisible()) {
    await open.click();
  }
  const prompt = page.getByRole('textbox', { name: 'Ask the dashboard' });
  await prompt.fill(message);
  await page.getByRole('button', { name: 'Send message' }).click();
  // The typing indicator shows until the reply's text starts; the composer is
  // usable again once the run is over.
  await expect(page.getByRole('status', { name: /^Assistant is/ })).toHaveCount(0);
  await expect(prompt).toBeEnabled();
}

/**
 * The only gadget's horizontal position once it stops moving: opening a side panel pushes the board
 * over with an animation, so a position read mid slide is neither the old place nor the new one.
 */
export async function settledGadgetX(page: Page): Promise<number> {
  let last = await gadgetX(page);
  for (let reads = 0; reads < 50; reads++) {
    await page.waitForTimeout(100);
    const now = await gadgetX(page);
    if (now === last) return now;
    last = now;
  }
  throw new Error('The gadget did not stop moving');
}

/** The horizontal position of the only gadget on the board, from its Remove button. */
export async function gadgetX(page: Page): Promise<number> {
  const box = await page.getByRole('button', { name: 'Remove', exact: true }).boundingBox();
  if (!box) throw new Error('No gadget on the board');
  return box.x;
}

/**
 * Reloads the page once the browser has stored the board as `rows` says: the number of gadgets in each column, such
 * as `['0,2']` for one row whose second column has two. The screen shows a change before it is stored, and a page
 * reloaded in between comes back without it.
 */
export async function reloadOnceStored(page: Page, rows: string[]): Promise<void> {
  const stored = () =>
    page.evaluate(
      () =>
        new Promise<string[]>((resolve, reject) => {
          const opening = indexedDB.open('armature-boards');
          opening.onerror = () => reject(opening.error);
          opening.onsuccess = () => {
            const reading = opening.result.transaction('copies').objectStore('copies').getAll();
            reading.onerror = () => reject(reading.error);
            reading.onsuccess = () => {
              opening.result.close();
              const boards = reading.result as { board: { rows: { columns: { gadgetInstance: unknown[] }[] }[] } }[];
              resolve(boards.flatMap(({ board }) => board.rows.map((row) => row.columns.map((column) => column.gadgetInstance.length).join())));
            };
          };
        })
    );
  await expect.poll(stored).toEqual(rows);
  await page.reload();
}

/** Picks a theme in the account menu's Appearance dialog (SPEC-INC-17) and closes it. */
export async function chooseTheme(page: Page, name: string): Promise<void> {
  await page.getByRole('button', { name: 'Account' }).click();
  await page.getByRole('menuitem', { name: 'Appearance' }).click();
  const dialog = page.getByRole('dialog', { name: 'Appearance' });
  await dialog.getByRole('radio', { name: new RegExp(`^${name}\\b`) }).click();
  await dialog.getByRole('button', { name: 'Close' }).click();
  await expect(dialog).toBeHidden();
}
