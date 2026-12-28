import { expect, test } from '@playwright/test';
import { stubAgentChat } from '../support/agent-stub';
import { browserOn, FakeBoardServer, syncStatus, titlesOn } from '../support/board-server-stub';
import { addGadget, askAssistant, createBoard } from '../support/host';

/**
 * INC-15a: the assistant writes into a gadget. The server has made the change when the reply arrives, so the board on
 * screen catches up by itself, the card shows the words before and after, and Undo puts them back.
 */
test('@sync what the assistant writes in a text gadget shows on the board, and can be undone', async ({ browser }) => {
  const server = new FakeBoardServer();
  const page = await browserOn(browser, server, test.info().project.use.baseURL!);
  await createBoard(page, 'Launch');
  await addGadget(page, 'Text');
  await expect.poll(() => titlesOn(server)).toContain('Launch');
  await expect.poll(() => [...server.boards.values()][0]!.gadgets.length).toBe(1);
  await expect(syncStatus(page)).toContainText('Synced');

  const [boardId, copy] = [...server.boards.entries()][0]!;
  const gadget = copy.gadgets[0]!;
  const old = gadget.properties as Record<string, never>;
  const written = structuredClone(old) as any;
  for (const field of written.gadget.propertyPages.flatMap((page: any) => page.properties)) {
    if (field.key === 'content') field.value = 'The launch went *well*.';
  }

  let state = 'APPLIED';
  await page.route('**/boardComposition/c-2**', async (route) => {
    if (route.request().method() === 'POST') {
      state = 'UNDONE';
      server.changeGadgetElsewhere(gadget.id, old);
    }
    await route.fulfill({
      json: {
        id: 'c-2',
        href: '/boardComposition/c-2',
        state,
        newBoard: false,
        proposal: { title: 'Launch' },
        changes: [{ op: 'changeGadget', gadget: gadget.id, title: 'Text', from: { title: 'Text', properties: old }, to: { title: 'Text', properties: written } }],
        _links: state === 'APPLIED' ? { 'arm:undo': { href: '/boardComposition/c-2/undo', title: 'Undo this composition' } } : {},
      },
    });
  });
  const sent = await stubAgentChat(page, 'reply-text', 'update-gadget');
  await askAssistant(page, 'Describe what is on this board');
  server.changeGadgetElsewhere(gadget.id, written);
  await askAssistant(page, 'Put that in the text gadget');
  // The gadget lights up for a moment, so that the change is seen (INC-16d).
  const edge = page.locator('.gadget-edge');
  await expect(edge).toHaveCount(1);

  // What the assistant needs for it: which board, and what "that" is.
  expect(sent[1]!.boardContext?.boardHref).toBe(`/board/${boardId}`);
  expect(sent[1]!.history?.map((said) => said.role)).toEqual(['user', 'assistant']);
  expect(sent[1]!.history?.[0]?.text).toBe('Describe what is on this board');

  const board = page.locator('.text-gadget-content, app-text-gadget');
  await expect(board.first()).toContainText('The launch went well.');
  await expect(edge).toHaveCount(0);
  await expect(page.locator('.gadget-text p')).toHaveText(['The launch went well.']); // whole again, after coming line by line
  const card = page.getByTestId('board-composition');
  await expect(card).toContainText('Changed on your board');
  await expect(card).toContainText('The launch went *well*.');
  await expect(card).toContainText('Enter your **markdown** text here.');
  await expect(card.getByRole('button', { name: 'Apply' })).toHaveCount(0);

  await card.getByRole('button', { name: 'Undo' }).click();
  await expect(card).toContainText('Undone');
  await expect(board.first()).toContainText('Enter your markdown text here.');
});
