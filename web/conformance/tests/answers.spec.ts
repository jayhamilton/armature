import { expect, test } from '@playwright/test';
import { stubAgentChat } from '../support/agent-stub';
import { stubAnswer } from '../support/answer-stub';
import { browserOn, FakeBoardServer } from '../support/board-server-stub';
import { DataStub } from '../support/data-stub';
import { askAssistant, createBoard } from '../support/host';

/**
 * INC-05c, the plan's *ask, answer, pin, return* in every host: the assistant answers with a gadget, Pin
 * puts it on the board on screen through the answer's own link, and the pinned gadget follows a change
 * in its data. The answer, the pin, the data link, and the stream are stubbed here; the backend's side is
 * tested in PinAndReturnTest and PinnedAnswerApiTest.
 */

const baseURL = () => test.info().project.use.baseURL!;

test('@sync an answer is pinned to the board on screen and its gadget follows a change', async ({ browser }) => {
  const server = new FakeBoardServer();
  const page = await browserOn(browser, server, baseURL());
  const data = new DataStub();
  data.value = [{ name: 'Main office router', failover: 'Standby' }];
  await data.serve(page);
  await stubAgentChat(page, 'answer-with-gadget');
  const answer = await stubAnswer(page, server, [{ name: 'Main office router', failover: 'Standby' }]);

  await createBoard(page, 'Services');
  await expect.poll(() => server.boards.size).toBe(1);
  await askAssistant(page, 'How are my devices?');

  const card = page.getByTestId('answer');
  await expect(card).toContainText('Devices');
  await expect(card.getByRole('cell', { name: 'Standby' })).toBeVisible();

  await card.getByRole('button', { name: 'Pin to board' }).click();
  await expect(card).toContainText('Pinned to Services');
  await expect(card).toContainText('Up to date');
  await expect(card.getByRole('button', { name: 'Pin to board' })).toHaveCount(0);
  expect(answer.pins).toEqual([[...server.boards.keys()][0]]);

  // The pinned gadget on the board reads its own data, and follows a change to it.
  await expect(page.getByRole('cell', { name: 'Standby' })).toHaveCount(2);
  data.value = [{ name: 'Main office router', failover: 'Active' }];
  data.changed(answer.gadgetId!);
  await expect(page.getByRole('cell', { name: 'Active' })).toBeVisible();
  await expect(card.getByRole('cell', { name: 'Standby' })).toBeVisible();
});
