import { expect, test } from '@playwright/test';
import { stubAgentChat, stubComposition } from '../support/agent-stub';
import { stubBackend } from '../support/backend-stub';
import { addGadget, askAssistant, createBoard, gadgetX, login, settledGadgetX } from '../support/host';

/**
 * INC-00e host parity: the assistant panel streams a reply, and every ui part
 * the backend sends acts on the board the same way in every host. Replies
 * come from fixtures/agui, so no backend or model is needed.
 */

test('a streamed reply appears in full and the typing indicator clears', async ({ page }) => {
  await stubBackend(page);
  const requests = await stubAgentChat(page, 'reply-text');
  await login(page);
  await createBoard(page, 'Plant floor');

  await page.getByRole('button', { name: 'Open assistant' }).click();
  await expect(page.getByText('What would you like to know?')).toBeVisible();
  // A thing to try fills the box; the person still sends it.
  await page.getByRole('button', { name: 'Make a board for the support team' }).click();
  await expect(page.getByRole('textbox', { name: 'Ask the dashboard' })).toHaveValue('Make a board for the support team');
  await askAssistant(page, 'What can you do?');

  await expect(page.getByText('What can you do?', { exact: true })).toBeVisible();
  await expect(page.getByText('I can build boards, add gadgets, and explain the current view.', { exact: true })).toBeVisible();
  expect(requests[0]?.message).toBe('What can you do?');
  expect(requests[0]?.boardContext?.boardTitle).toBe('Plant floor');
  expect(requests[0]?.gadgetLibrary?.map((g) => g.componentType)).toContain('TextComponent');
});

test('a reply made with a service\'s steps says whose they were', async ({ page }) => {
  await stubBackend(page);
  await stubAgentChat(page, 'reply-with-skill');
  await login(page);

  await page.getByRole('button', { name: 'Open assistant' }).click();
  await askAssistant(page, 'Our site is slow.');

  await expect(page.getByText('The site is slow.', { exact: true })).toBeVisible();
  await expect(
    page.getByText('The assistant was given steps by Hosting for this answer (investigate-slowdown).', { exact: true }),
  ).toBeVisible();
});

test('a gadget suggestion adds the gadget with the title the model chose', async ({ page }) => {
  await stubBackend(page);
  await stubAgentChat(page, 'add-gadget');
  await login(page);
  await createBoard(page, 'Notes');

  await askAssistant(page, 'Add a text gadget for shift notes');

  await expect(page.getByText('Added ✓')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Remove', exact: true })).toHaveCount(1);
  // The suggestion card in the panel and the gadget's own header on the board.
  await expect(page.getByText('Shift notes', { exact: true })).toHaveCount(2);
});

test('the board list switches to the board picked', async ({ page }) => {
  await stubBackend(page);
  await stubAgentChat(page, 'board-list');
  await login(page);
  await createBoard(page, 'Plant floor');
  await createBoard(page, 'Sales');
  const boards = page.getByRole('navigation');

  await askAssistant(page, 'Show my boards');
  const card = page.getByText('Your boards').locator('..');
  await expect(card.getByRole('listitem').filter({ hasText: 'Sales' })).toBeVisible();

  await card.getByRole('listitem').filter({ hasText: 'Plant floor' }).getByRole('button', { name: 'Switch' }).click();
  await expect(boards.locator('[aria-current="page"]')).toContainText('Plant floor');
});

test('move and remove act on the gadget whose title matches, and an unmatched title changes nothing', async ({
  page,
}) => {
  await stubBackend(page);
  const requests = await stubAgentChat(page, 'move-gadget', 'remove-missing-gadget', 'remove-gadget');
  await login(page);
  await createBoard(page, 'Shift');
  await addGadget(page, 'Text');
  // Open the panel first: it pushes the board aside, which moves the gadget on screen too.
  await page.getByRole('button', { name: 'Open assistant' }).click();
  await expect(page.getByRole('textbox', { name: 'Ask the dashboard' })).toBeVisible();
  const before = await settledGadgetX(page);

  await askAssistant(page, 'Move the text gadget right');
  await expect(page.getByText('Moved right ✓')).toBeVisible();
  await expect.poll(() => gadgetX(page)).toBeGreaterThan(before);
  expect(requests[0]?.boardGadgets?.map((g) => g.title)).toEqual(['Text']);

  await askAssistant(page, 'Remove the weather gadget');
  await expect(page.getByText(`Couldn't find a gadget matching "weather" on this board.`)).toBeVisible();
  await expect(page.getByRole('button', { name: 'Remove', exact: true })).toHaveCount(1);

  await askAssistant(page, 'Remove the text gadget');
  await expect(page.getByText('Removed ✓')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Remove', exact: true })).toHaveCount(0);
});

test('a row is added, and a layout change for a row that does not exist changes nothing', async ({ page }) => {
  await stubBackend(page);
  await stubAgentChat(page, 'add-row', 'row-layout-missing-row');
  await login(page);
  await createBoard(page, 'Rows');

  await askAssistant(page, 'Add a row');
  await expect(page.getByText('Row added ✓')).toBeVisible();

  await askAssistant(page, 'Make row 5 three columns');
  await expect(page.getByText("Couldn't find row 5 on this board.")).toBeVisible();
});

test('a run error shows the error reply and the assistant can be asked again', async ({ page }) => {
  await stubBackend(page);
  await stubAgentChat(page, 'run-error', 'reply-text');
  await login(page);
  await createBoard(page, 'Plant floor');

  await askAssistant(page, 'Hello?');
  await expect(page.getByText("Sorry, I couldn't reach the dashboard assistant. Please try again.")).toBeVisible();

  await askAssistant(page, 'What can you do?');
  await expect(page.getByText('I can build boards, add gadgets, and explain the current view.', { exact: true })).toBeVisible();
});

test('a proposed board shows its changes, and applies and undoes only through its links', async ({ page }) => {
  await stubBackend(page);
  await stubAgentChat(page, 'compose-board');
  const composition = await stubComposition(page);
  await login(page);

  await askAssistant(page, 'Build me a sales board');
  const card = page.getByTestId('board-composition');
  await expect(card).toContainText('Proposed new board');
  await expect(card.getByRole('listitem')).toHaveText([
    'Renames the board to "Sales"',
    'Adds a row with two equal columns',
    'Adds "Revenue"',
    'Adds "Deals by stage"',
  ]);
  await expect(card.getByRole('button', { name: 'Undo' })).toHaveCount(0);

  await card.getByRole('button', { name: 'Apply' }).click();
  await expect(card).toContainText('Applied');
  await expect(card.getByRole('button', { name: 'Apply' })).toHaveCount(0);
  await expect(card.getByRole('button', { name: 'Reject' })).toHaveCount(0);

  await card.getByRole('button', { name: 'Undo' }).click();
  await expect(card).toContainText('Undone');
  await expect(card.getByRole('button')).toHaveCount(0);
  expect(composition.taken).toEqual(['apply', 'undo']);
});
