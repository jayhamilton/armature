import { expect, test } from '@playwright/test';
import { stubAgentChat } from '../support/agent-stub';
import { stubBackend } from '../support/backend-stub';
import { askAssistant, login } from '../support/host';

/**
 * SPEC-INC-18, 18d: a reply grounded in the guides shows as markdown, links the sections it used, lists them on a
 * Sources card, and opens a section in the help panel at its heading. A link to a section the guides do not have shows
 * as its words. The reply comes from fixtures/agui/help-answer.json and the page from the stub below, so no backend or
 * model is needed.
 */

const SHARE_A_BOARD = `---
title: Share a board
description: Let someone else see or change a board.
---

# Share a board

Who can see a board is up to its owner.

## Steps

1. Open the board and choose Share.
2. Pick a person and a role.

## Rules

One role per person.
`;

test('a reply from the guides links its sections and opens them in the help panel', async ({ page }) => {
  await stubBackend(page);
  await stubAgentChat(page, 'help-answer');
  await page.route('**/help/tasks/share-a-board', (route) =>
    route.fulfill({ contentType: 'text/markdown', body: SHARE_A_BOARD }),
  );
  await login(page);

  await page.getByRole('button', { name: 'Open assistant' }).click();
  await askAssistant(page, 'How do I share a board?');

  // Markdown: the bold word is bold, the cited section is a link, a link to nowhere is only its words.
  await expect(page.locator('strong', { hasText: 'Share' })).toBeVisible();
  const reply = page.locator('.agent-panel-reply, .agent-panel__reply');
  await expect(reply.getByRole('link', { name: 'Share a board' })).toBeVisible();
  await expect(reply.getByText('this page', { exact: false })).toBeVisible();
  await expect(reply.getByRole('link', { name: 'this page' })).toHaveCount(0);

  await expect(page.getByText('Sources', { exact: true })).toBeVisible();
  await expect(page.getByRole('button', { name: /Share a board > Steps/ })).toBeVisible();

  await reply.getByRole('link', { name: 'Share a board' }).click();
  await expect(page.getByText('Help: Share a board')).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Steps' })).toBeVisible();
  await expect(page.getByText('Pick a person and a role.')).toBeVisible();
});

test('the Sources card opens its section in the help panel too', async ({ page }) => {
  await stubBackend(page);
  await stubAgentChat(page, 'help-answer');
  await page.route('**/help/tasks/share-a-board', (route) =>
    route.fulfill({ contentType: 'text/markdown', body: SHARE_A_BOARD }),
  );
  await login(page);

  await page.getByRole('button', { name: 'Open assistant' }).click();
  await askAssistant(page, 'How do I share a board?');
  await page.getByRole('button', { name: /Share a board > Steps/ }).click();

  await expect(page.getByText('Help: Share a board > Steps')).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Rules' })).toBeVisible();
});
