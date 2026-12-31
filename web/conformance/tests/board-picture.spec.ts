import { expect, test } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';
import { createBoard, login } from '../support/host';

/** The picture beside a board's heading (SPEC-INC-21, 21d): picked for a new board, and changed or taken away. */

test('a board has a picture beside its heading, which can be changed or taken away', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Shop');

  const picture = page.locator('.banner-illustration');
  await expect(picture).toBeVisible();

  await page.getByRole('button', { name: 'Change the picture' }).click();
  await page.getByRole('button', { name: 'Team', exact: true }).click();
  await expect(picture).toHaveAttribute('src', /team\.svg$/);

  await page.getByRole('button', { name: 'Change the picture' }).click();
  await page.getByRole('button', { name: 'No picture' }).click();
  await expect(picture).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Add a picture' })).toBeVisible();
});
