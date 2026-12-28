import { mkdirSync, readFileSync } from 'node:fs';
import { dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { expect, test, type Browser, type Locator, type Page } from '@playwright/test';
import { addGadget, createBoard, openSettings } from '../support/host';
import { callTool } from '../support/mcp';

/**
 * The user guide's pictures, taken from the running app: the demo's people, boards, and services (see README.md
 * here). Only the assistant's words are scripted (decision 10: nothing here needs a model); the board it proposes
 * and the answer it gives are made by the backend, through the same tools a model calls.
 */
const BACKEND = process.env.ARMATURE_E2E_BACKEND ?? 'http://localhost:8080';
const HERE = dirname(fileURLToPath(import.meta.url));
const REPO = `${HERE}/../../..`;
const IMAGES = `${REPO}/docs/help/images`;
const QUESTION = "Why was my bill higher this month, and is it related to last week's slowdown?";
const BOARD = 'December bill';

test.describe.configure({ mode: 'serial' });
let alice: Page;

test.beforeAll(async ({ browser }) => {
  mkdirSync(IMAGES, { recursive: true });
  alice = await signedIn(browser, 'alice@example.com');
  await scenario('billed');
});
test.afterAll(() => scenario('billed'));

const scenario = (step: string) => fetch(`${BACKEND}/demo/scenario/${step}`, { method: 'POST' });

/** Saves a picture, with a ring around the control the page's text is about. */
async function picture(page: Page, name: string, { ring = [] }: { ring?: Locator[] } = {}): Promise<void> {
  await page.evaluate(() => window.scrollTo(0, 0));
  await page.mouse.move(2, 890);
  await page.waitForTimeout(1800); // panels and chart bars have finished moving: a bar still growing shows a wrong value
  for (const control of ring) {
    const box = (await control.boundingBox())!;
    await page.evaluate(({ x, y, width, height }) => {
      const mark = document.createElement('div');
      mark.className = 'guide-ring';
      mark.style.cssText = `position:fixed;left:${x - 5}px;top:${y - 5}px;width:${width + 10}px;height:${height + 10}px;`
        + 'border:3px solid #f57c00;border-radius:10px;z-index:99999;pointer-events:none;box-sizing:border-box';
      document.body.append(mark);
    }, box);
  }
  await page.screenshot({ path: `${IMAGES}/${name}.png`, animations: 'disabled' });
  await page.evaluate(() => document.querySelectorAll('.guide-ring').forEach((mark) => mark.remove()));
}

async function signedIn(browser: Browser, email: string, on?: (page: Page) => Promise<void>): Promise<Page> {
  const page = await (await browser.newContext({ ...test.info().project.use })).newPage();
  await page.goto('/');
  await page.getByRole('button', { name: 'Sign in' }).click();
  await page.getByLabel('Username').fill(email);
  await page.getByLabel('Password').fill('armature-demo');
  await on?.(page);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('button', { name: 'Settings', exact: true })).toBeVisible();
  return page;
}

/** The assistant answers the next question with these words and this card. */
async function reply(page: Page, words: string, componentType: string, resource: { id: string; href: string }): Promise<void> {
  const events = [
    { type: 'RUN_STARTED', threadId: 't', runId: 'r' },
    { type: 'TEXT_MESSAGE_START', messageId: 'm' },
    { type: 'TEXT_MESSAGE_CONTENT', messageId: 'm', delta: words },
    { type: 'TEXT_MESSAGE_END', messageId: 'm' },
    { type: 'CUSTOM', name: 'ui-part', value: { id: 1, text: null, type: 'component', componentType, payload: JSON.stringify(resource) } },
    { type: 'RUN_FINISHED', threadId: 't', runId: 'r' },
  ];
  await page.unroute('**/api/agent/chat');
  await page.route('**/api/agent/chat', (route) => route.fulfill({
    status: 200, contentType: 'text/event-stream', body: events.map((event) => `data:${JSON.stringify(event)}\n\n`).join(''),
  }));
}

async function csrf(page: Page): Promise<Record<string, string>> {
  const token = (await page.context().cookies()).find((cookie) => cookie.name === 'XSRF-TOKEN')?.value;
  return token ? { 'X-XSRF-TOKEN': token } : {};
}

/** A gadget as the library makes it, reading one of the demo capabilities' data views. */
function gadget(type: string, title: string, column: number, capability: string, view: number, values: Record<string, unknown> = {}) {
  const library = JSON.parse(readFileSync(`${REPO}/web/hosts/react/public/assets/api/library.json`, 'utf8')) as Entry[];
  const entry = structuredClone(library.find((one) => one.componentType === type)!);
  const manifest = JSON.parse(readFileSync(`${REPO}/capabilities/${capability}/manifest.json`, 'utf8'));
  const source = manifest.contributes.dataSources[view];
  for (const page of entry.propertyPages) {
    for (const property of page.properties) {
      const set = { ...source.values, ...values, title }[property.key as string];
      if (set !== undefined) property.value = set;
      if (property.key === 'subtitle') property.value = '';
    }
  }
  return { '@type': type, title, column, properties: { gadget: { ...entry, title, subtitle: '' }, dataSource: source.source } };
}
interface Entry { componentType: string; propertyPages: { properties: { key: string; value: unknown }[] }[] }

const openBoard = (title: string) => alice.getByRole('navigation').getByText(title).first().click();
const ask = (page: Page) => page.getByRole('textbox', { name: 'Ask the dashboard' });
const close = (page: Page, name: string) => page.getByRole('button', { name, exact: true }).click();

test('sign in', async ({ browser }) => {
  const page = await signedIn(browser, 'bob@example.com', (form) => picture(form, 'sign-in'));
  await page.context().close();
});

test('ask, and apply the proposed board', async () => {
  const proposal = {
    title: BOARD,
    rows: [
      { structure: 'two_col_equal', gadgets: [
        gadget('BarChartComponent', 'Charges by service (USD)', 0, 'billing', 0),
        gadget('LineChartComponent', 'Visitors by day (thousands)', 1, 'traffic', 0)] },
      { structure: 'two_col_equal', gadgets: [
        gadget('StatisticComponent', 'Site speed', 0, 'hosting', 0),
        gadget('TableComponent', 'Servers', 1, 'servers', 0)] },
    ],
  };
  const made = await alice.request.post('/boardComposition', { data: { proposal }, headers: await csrf(alice) });
  expect(made.status(), await made.text()).toBe(201);
  await reply(alice, 'Your December bill is USD 254.50, USD 84.50 more than usual, for extra servers. It is related: your sale slowed the '
    + 'site down on Dec 8 and 9, and scaling added two servers to keep up. Here is a board that shows it.', 'board-composition', await made.json());

  const open = alice.getByRole('button', { name: 'Open assistant' });
  if (await open.isVisible()) await open.click();
  await ask(alice).fill(QUESTION);
  await picture(alice, 'ask-the-assistant', { ring: [alice.getByRole('button', { name: 'Send message' })] });
  await close(alice, 'Send message');
  const card = alice.getByTestId('board-composition');
  await expect(card.getByRole('button', { name: 'Apply' })).toBeVisible();
  await card.getByRole('button', { name: 'Apply' }).scrollIntoViewIfNeeded();
  await picture(alice, 'proposed-board', { ring: [card.getByRole('button', { name: 'Apply' })] });
  await card.getByRole('button', { name: 'Apply' }).click();
  await expect(card).toContainText('Applied');
  await openBoard(BOARD);
  await expect(alice.getByText('Servers').first()).toBeAttached();
  await close(alice, 'Close assistant');
  await alice.getByRole('button', { name: 'Layout', exact: true }).click();
  await alice.getByRole('button', { name: 'Full', exact: true }).click();
  await close(alice, 'Close board layouts panel');
  await picture(alice, 'board');
});

test('add a gadget, and get help on one', async () => {
  await alice.getByRole('button', { name: 'Add gadget', exact: true }).click();
  const add = alice.getByRole('button', { name: 'Add Bar Chart', exact: true });
  await expect(add).toBeVisible();
  await picture(alice, 'gadget-library', { ring: [alice.getByRole('button', { name: 'Add gadget', exact: true }), add] });
  await close(alice, 'Close gadget library panel');
  await alice.getByRole('button', { name: 'Help', exact: true }).nth(1).click();
  await expect(alice.getByRole('button', { name: 'Close help panel' })).toBeVisible();
  await picture(alice, 'gadget-help');
  await close(alice, 'Close help panel');
});

test('layout, and what a board offers in its state', async () => {
  await alice.getByRole('button', { name: 'Layout', exact: true }).click();
  await picture(alice, 'board-layout');
  await close(alice, 'Close board layouts panel');
  await alice.getByRole('button', { name: /^Publish/ }).click();
  await expect(alice.getByText('Published', { exact: true })).toBeVisible();
  await alice.getByRole('button', { name: 'More board actions' }).click();
  await expect(alice.getByRole('menuitem', { name: 'Lock board' })).toBeVisible();
  await picture(alice, 'board-actions');
  await alice.keyboard.press('Escape');
});

test('create a board', async () => {
  const dialog = await openSettings(alice, 'Boards');
  await dialog.getByRole('textbox', { name: 'Title' }).fill('Online store');
  await dialog.getByRole('textbox', { name: 'Description' }).fill('What the shop team watches');
  await picture(alice, 'create-a-board', { ring: [dialog.getByRole('button', { name: 'Add', exact: true })] });
  await close(alice, 'Close');
  await createBoard(alice, 'Online store');
});

test('define an endpoint, make a dataset, and choose it for a gadget', async ({ browser }) => {
  const erin = await signedIn(browser, 'erin@example.com');
  const endpoints = await openSettings(erin, 'Endpoints');
  await endpoints.getByRole('textbox', { name: 'Name' }).fill('Monthly charges');
  await endpoints.getByRole('textbox', { name: 'Address' }).fill('/demo/billing/charge');
  await endpoints.getByRole('button', { name: 'Test', exact: true }).click();
  await expect(endpoints.getByText(/Can be drawn as it is by: .*Table/)).toBeVisible();
  await picture(erin, 'define-an-endpoint', { ring: [endpoints.getByRole('button', { name: 'Test', exact: true })] });
  await endpoints.getByRole('button', { name: 'Add', exact: true }).click();
  await expect(endpoints.getByRole('row', { name: /Monthly charges/ })).toBeVisible();
  await endpoints.getByRole('tab', { name: 'Capabilities' }).click();
  await expect(endpoints.getByRole('row', { name: /Hosting/ }).first()).toBeVisible();
  await picture(erin, 'capabilities');
  await erin.context().close();

  const datasets = await openSettings(alice, 'Datasets');
  await datasets.getByRole('combobox', { name: 'Endpoint', exact: true }).selectOption('Monthly charges');
  await datasets.getByRole('button', { name: 'Read', exact: true }).click();
  await datasets.getByRole('combobox', { name: 'What to show' }).selectOption({ label: 'A name and a number from each row' });
  await datasets.getByRole('combobox', { name: 'Name', exact: true }).selectOption('/name');
  await datasets.getByRole('combobox', { name: 'Number' }).selectOption('/amount/value');
  await datasets.getByRole('textbox', { name: 'Name', exact: true }).fill('Charges this month');
  await expect(datasets.getByRole('group', { name: 'Preview' })).toBeVisible();
  await datasets.getByRole('group', { name: 'Preview' }).scrollIntoViewIfNeeded();
  await picture(alice, 'make-a-dataset');
  await datasets.getByRole('button', { name: 'Save dataset' }).click();
  await expect(datasets.getByRole('row', { name: /Charges this month/ })).toBeVisible();
  await datasets.getByRole('button', { name: 'Close' }).click();

  await addGadget(alice, 'Bar Chart');
  await alice.getByRole('button', { name: 'Configure', exact: true }).click();
  await alice.getByRole('textbox', { name: 'Title', exact: true }).fill('Charges this month');
  const choose = alice.getByRole('button', { name: /^Data source:/ });
  await choose.click();
  const dataset = alice.getByRole('menuitem', { name: 'Charges this month' });
  await expect(dataset).toBeVisible();
  await picture(alice, 'choose-a-data-source');
  await dataset.click();
  await expect(dataset).toHaveCount(0);
  const save = alice.getByRole('button', { name: 'Save', exact: true });
  await picture(alice, 'configure-a-gadget', { ring: [choose, save] });
  await save.click();
  await close(alice, 'Close configuration panel');
});

test('pin an answer', async () => {
  const made = await callTool(alice, BACKEND, 'answer_with_gadget', { question: 'How are my servers?', view: 'servers', title: 'My servers' });
  const href = made.answer as string;
  await reply(alice, 'Your three servers are running. The two that scaling added for the sale have been removed.', 'answer', { id: href.split('/').pop()!, href });
  await alice.getByRole('button', { name: 'Open assistant' }).click();
  await ask(alice).fill('How are my servers?');
  await close(alice, 'Send message');
  const pin = alice.getByRole('button', { name: 'Pin to board' });
  await expect(pin).toBeVisible();
  await pin.scrollIntoViewIfNeeded();
  await picture(alice, 'pin-an-answer', { ring: [pin] });
  await pin.click();
  await expect(alice.getByText('Up to date')).toBeVisible();
  await picture(alice, 'pinned-answer');
  await close(alice, 'Close assistant');
});

test('run a command while the site is slow', async () => {
  await addGadget(alice, 'Site health');
  await scenario('slowdown');
  const commands = alice.getByRole('button', { name: 'Commands', exact: true }).first();
  await expect(commands).toBeVisible({ timeout: 20_000 });
  await commands.click();
  await expect(alice.getByRole('menuitem', { name: 'Open a support ticket' })).toBeVisible();
  await picture(alice, 'run-a-command');
  await alice.keyboard.press('Escape');
  await scenario('billed');
});

test('a sync conflict', async () => {
  await openBoard('Online store');
  const boards = (await (await alice.request.get('/board', { headers: { Accept: 'application/json' } })).json()) as { id: string; title: string }[];
  const { id } = boards.find((board) => board.title === 'Online store')!;
  // Working offline, while someone else saves the same board.
  await alice.context().setOffline(true);
  const read = await alice.request.get(`/board/${id}`);
  const saved = await alice.request.patch(`/board/${id}`, {
    headers: { ...(await csrf(alice)), 'Content-Type': 'application/merge-patch+json', 'If-Match': read.headers()['etag'] },
    data: JSON.stringify({ description: 'Changed on another device' }),
  });
  expect(saved.status(), await saved.text()).toBe(200);
  await alice.getByRole('button', { name: 'Layout', exact: true }).click();
  await alice.getByRole('button', { name: 'Narrow', exact: true }).click();
  await close(alice, 'Close board layouts panel');
  await alice.context().setOffline(false);
  await alice.getByRole('status', { name: 'Sync status' }).getByRole('button', { name: /changed somewhere else/ }).click();
  await expect(alice.getByRole('button', { name: 'Reapply my changes' })).toBeVisible();
  await picture(alice, 'sync-conflict');
});

test('the assistant writes in a gadget', async ({ browser }) => {
  const page = await signedIn(browser, 'alice@example.com'); // without the conflict of the picture before
  const words = '## December at a glance\n\nThe bill is **USD 254.50**. Website hosting is the largest charge, at USD 120, and two extra '
    + 'servers added USD 84.50.';
  const library = JSON.parse(readFileSync(`${REPO}/web/hosts/react/public/assets/api/library.json`, 'utf8')) as Entry[];
  const notes = (content?: string) => {
    const entry = structuredClone(library.find((one) => one.componentType === 'TextComponent')!);
    const field = entry.propertyPages.flatMap((one) => one.properties).find((property) => property.key === 'content')!;
    if (content !== undefined) field.value = content;
    return { '@type': 'TextComponent', title: 'Notes', column: 0, properties: { gadget: { ...entry, title: 'Notes', subtitle: '' } } };
  };
  const post = async (href: string, data?: unknown) => {
    const answered = await page.request.post(href, { ...(data ? { data } : {}), headers: await csrf(page) });
    expect(answered.ok(), await answered.text()).toBe(true);
    return answered.json();
  };
  const proposal = { title: 'December notes', rows: [
    { structure: 'one_col', gadgets: [notes()] },
    { structure: 'one_col', gadgets: [gadget('BarChartComponent', 'Charges by service (USD)', 0, 'billing', 0)] },
  ] };
  const made = await post('/boardComposition', { proposal });
  await post(`${made.href}/apply`);
  await page.reload();
  await page.getByRole('navigation').getByText('December notes').first().click();
  await expect(page.locator('.board-row').getByText('Notes', { exact: true })).toBeVisible();

  // What update_gadget does: the same board but for the one gadget, proposed and applied in one step.
  const { proposal: placed } = made;
  const rows = placed.rows.map((row: any) => ({ ...row, gadgets: row.gadgets.map((one: any) =>
    one['@type'] === 'TextComponent' ? { ...notes(words), id: one.id } : { id: one.id, column: one.column }) }));
  const written = await post('/boardComposition', { board: made.board, proposal: { ...placed, rows } });
  await post(`${written.href}/apply`);
  await reply(page, 'I described the board in your Notes gadget.', 'board-composition', { id: written.id, href: written.href, applied: true } as never);
  const open = page.getByRole('button', { name: 'Open assistant' });
  if (await open.isVisible()) await open.click();
  await ask(page).fill('Describe what is on this board and put the answer in the text gadget');
  await close(page, 'Send message');
  const undo = page.getByTestId('board-composition').last().getByRole('button', { name: 'Undo' });
  await expect(undo).toBeVisible();
  await expect(page.locator('.text-gadget-content')).toContainText('two extra servers added');
  // Only the conversation scrolls to the card, not the page behind it.
  await undo.evaluate((button) => {
    const conversation = button.closest<HTMLElement>('.agent-panel-conversation')!;
    conversation.scrollTop = conversation.scrollHeight;
    document.scrollingElement!.scrollTop = 0;
  });
  await picture(page, 'assistant-writes', { ring: [undo] });
  await page.context().close();
});
