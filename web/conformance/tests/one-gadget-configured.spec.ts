import { expect, test } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { addGadget, createBoard, login } from '../support/host';

/**
 * The configuration panel shows one gadget's settings, so one gadget is configured at a time. Choosing Configure on
 * a second gadget used to leave the first one showing its ring, tinted header and "Configuring" tag, though the panel
 * had moved on to the second. Now the first leaves configuration mode, and what was typed for it is kept.
 */
test('configuring a second gadget takes the first out of configuration mode and keeps its changes', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Shop');
  await addGadget(page, 'Bar Chart');
  await page.waitForTimeout(1100); // a second add within a second is ignored
  await addGadget(page, 'Bar Chart');
  await page.waitForTimeout(1000); // the library panel closing and the cards settling

  const cards = page.locator('.gadget-card');
  await expect(cards).toHaveCount(2);
  const first = cards.nth(0);
  const second = cards.nth(1);
  const tag = (card: typeof first) => card.getByText('Configuring', { exact: true });
  const panel = page.getByRole('tabpanel', { name: 'Configuration' });

  await first.getByRole('button', { name: 'Configure', exact: true }).click();
  await expect(tag(first)).toBeVisible();
  // Typed just before moving on, so the change may still be waiting to be sent when the panel switches.
  await panel.getByRole('textbox', { name: 'Title', exact: true }).fill('Line A');

  await second.getByRole('button', { name: 'Configure', exact: true }).click();
  await expect(tag(second)).toBeVisible();
  await expect(tag(first)).toBeHidden();
  await expect(page.getByText('Configuring', { exact: true })).toHaveCount(1);
  await expect(first.locator('.gadget-header')).not.toHaveClass(/in-config/);
  await expect(first.getByRole('button', { name: 'Configure', exact: true })).toBeVisible();
  await expect(second.getByRole('button', { name: 'Exit Configuration', exact: true })).toBeVisible();

  // The panel now shows the second gadget, and the first kept the title typed for it.
  await expect(panel.getByRole('textbox', { name: 'Title', exact: true })).toHaveValue('Bar Chart');
  await expect(first.getByRole('heading', { name: 'Line A' })).toBeVisible();
  await expect(second.getByRole('heading', { name: 'Bar Chart' })).toBeVisible();

  // Closing the panel ends configuration mode on the second gadget too.
  await page.getByRole('button', { name: 'Close configuration panel' }).click();
  await expect(page.getByText('Configuring', { exact: true })).toHaveCount(0);

  // And the first gadget can be configured again from its own button.
  await first.getByRole('button', { name: 'Configure', exact: true }).click();
  await expect(tag(first)).toBeVisible();
  await expect(panel.getByRole('textbox', { name: 'Title', exact: true })).toHaveValue('Line A');
});
