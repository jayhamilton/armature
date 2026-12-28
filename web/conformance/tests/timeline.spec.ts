import { expect, test } from '@playwright/test';
import { browserOn, FakeBoardServer } from '../support/board-server-stub';
import { DataStub } from '../support/data-stub';
import { addGadget, createBoard } from '../support/host';

/**
 * Show Timeline (review entry 9): a line chart with enough days shows a strip under it that chooses the first and
 * last day drawn. The strip belongs to @armature/elements, so both hosts show the same one.
 */

const baseURL = () => test.info().project.use.baseURL!;

test('@sync a line chart with many days chooses the days it shows on its timeline', async ({ browser }) => {
  const server = new FakeBoardServer();
  const page = await browserOn(browser, server, baseURL());
  const data = new DataStub();
  data.value = Array.from({ length: 10 }, (_, index) => ({ name: `Dec ${index + 1}`, value: (index * 7) % 11 }));
  await data.serve(page);

  await createBoard(page, 'Visits');
  await addGadget(page, 'Line Chart');
  // The sample has four months: too few for a timeline.
  await expect(page.getByRole('slider', { name: 'Show from' })).toHaveCount(0);

  await expect.poll(() => [...server.boards.values()].flatMap((copy) => copy.gadgets).length).toBe(1);
  const gadget = [...server.boards.values()].flatMap((copy) => copy.gadgets)[0]!;
  server.changeGadgetElsewhere(gadget.id, {
    ...(gadget.properties as Record<string, never>),
    dataSource: { '@type': 'RestSource', endpoint: { id: 'ep-visits' }, updateMode: 'poll' },
  });
  await page.evaluate(() => window.dispatchEvent(new Event('focus')));

  const from = page.getByRole('slider', { name: 'Show from' });
  const to = page.getByRole('slider', { name: 'Show to' });
  await expect(from).toHaveAttribute('aria-valuetext', 'Dec 1');
  await expect(to).toHaveAttribute('aria-valuetext', 'Dec 10');

  await from.focus();
  await page.keyboard.press('ArrowRight');
  await page.keyboard.press('ArrowRight');
  await expect(from).toHaveAttribute('aria-valuetext', 'Dec 3');
  await to.focus();
  await page.keyboard.press('Home');
  // The two ends do not cross.
  await expect(to).toHaveAttribute('aria-valuetext', 'Dec 3');
});
