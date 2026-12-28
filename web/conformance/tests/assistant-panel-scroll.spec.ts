import { expect, test } from '@playwright/test';
import { stubAgentChat } from '../support/agent-stub';
import { addGadget, askAssistant, createBoard, login } from '../support/host';

/** INC-15a: on a board taller than the screen, a message to the assistant leaves the page where it was. */
test('sending a message does not move the page behind the assistant', async ({ page }) => {
  await page.setViewportSize({ width: 1280, height: 560 });
  await login(page);
  await createBoard(page, 'Tall');
  await addGadget(page, 'Bar Chart');
  await addGadget(page, 'Text');
  await stubAgentChat(page, 'reply-text');
  await askAssistant(page, 'Hello');

  // Something that hides its overflow has no scrollbar, so a person could not bring back what moved out of sight.
  const moved = await page.evaluate(() => [...document.querySelectorAll('*')]
    .filter((element) => element.scrollTop > 0 && getComputedStyle(element).overflowY === 'hidden')
    .map((element) => element.className));
  expect(moved).toEqual([]);
});
