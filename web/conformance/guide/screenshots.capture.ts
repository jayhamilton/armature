import { mkdirSync, readFileSync } from 'node:fs';
import { expect, test, type Locator, type Page } from '@playwright/test';
import { addGadget, createBoard, openSettings } from '../support/host';
import { callTool } from '../support/mcp';
import { BACKEND, REPO, csrf, gadget, helpReply, pictureAt, reply, scenario, signedIn, type Entry } from './support';

/**
 * The user guide's pictures, taken from the running app in dark mode: the demo's people, boards, and services (see README.md
 * here). Only the assistant's words are scripted (decision 10: nothing here needs a model); the board it proposes
 * and the answer it gives are made by the backend, through the same tools a model calls.
 */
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

const picture = (page: Page, name: string, options?: { ring?: Locator[] }) => pictureAt(page, `${IMAGES}/${name}.png`, options);


const openBoard = (title: string) => alice.getByRole('navigation').getByText(title).first().click();
const ask = (page: Page) => page.getByRole('textbox', { name: 'Ask the dashboard' });
const close = (page: Page, name: string) => page.getByRole('button', { name, exact: true }).click();

/** Chooses a theme in the account menu's Appearance dialog and closes it. */
async function useTheme(page: Page, name: string, id: string): Promise<void> {
  await page.getByRole('button', { name: 'Account' }).click();
  await page.getByRole('menuitem', { name: 'Appearance' }).click();
  const dialog = page.getByRole('dialog', { name: 'Appearance' });
  await dialog.getByRole('radio', { name: new RegExp(`^${name}\\b`) }).click();
  await expect(page.locator('body')).toHaveAttribute('data-theme', id);
  await close(page, 'Close');
  // While the dialog closes, the rest of the page is hidden from the accessibility tree, and buttons cannot be found.
  await expect(dialog).toBeHidden();
}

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

test('make one gadget transparent', async () => {
  // Report, the pictures' theme, draws every gadget without a card, so these two are in a theme with cards.
  await useTheme(alice, 'Armature dark', 'armature-dark');
  const title = alice.getByRole('heading', { name: 'Site speed', exact: true });
  const card = alice.locator('.gadget-card', { has: title });
  await title.hover();
  await card.getByRole('button', { name: 'Configure', exact: true }).click();
  const setting = alice.getByRole('tabpanel', { name: 'Configuration' }).getByRole('checkbox', { name: 'Transparent background' });
  await setting.scrollIntoViewIfNeeded();
  await setting.check();
  await close(alice, 'Save');
  await picture(alice, 'transparent-gadget-setting', { ring: [setting] });
  await close(alice, 'Close configuration panel');
  await picture(alice, 'transparent-gadget');
  // Its card again, for the pictures after this one.
  await title.hover();
  await card.getByRole('button', { name: 'Configure', exact: true }).click();
  await setting.uncheck();
  await close(alice, 'Save');
  await close(alice, 'Close configuration panel');
  await useTheme(alice, 'Report', 'report');
});

test('ask about Armature, and read where the answer came from', async () => {
  const share = { title: 'Share a board', heading: 'Share a board > Steps', href: '/help/tasks/share-a-board#steps', guide: 'user',
    topic: 'tasks/share-a-board', anchor: 'steps', site: 'tasks/share-a-board#steps' };
  const roles = { title: 'Roles and permissions', heading: 'Roles and permissions', href: '/help/concepts/roles-and-permissions', guide: 'user',
    topic: 'concepts/roles-and-permissions', anchor: '', site: 'concepts/roles-and-permissions' };
  await helpReply(alice, 'Open the board, choose **More board actions**, then **Share board**. Pick a person and a role, Viewer, Editor, '
    + 'or Owner, and select **Share**. See [Share a board](/help/tasks/share-a-board#steps).', { cited: [share, roles], read: [], invalidLinks: [] });
  const open = alice.getByRole('button', { name: 'Open assistant' });
  if (await open.isVisible()) await open.click();
  await ask(alice).fill('How do I share a board?');
  await close(alice, 'Send message');
  const sources = alice.getByRole('button', { name: /Share a board > Steps/ });
  await expect(sources).toBeVisible();
  await sources.scrollIntoViewIfNeeded();
  await picture(alice, 'ask-about-armature', { ring: [sources] });
  await close(alice, 'Close assistant');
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

test('choose a theme', async () => {
  await alice.getByRole('button', { name: 'Account' }).click();
  await alice.getByRole('menuitem', { name: 'Appearance' }).click();
  const dialog = alice.getByRole('dialog', { name: 'Appearance' });
  const cosmic = dialog.getByRole('radio', { name: /^Cosmic\b/ });
  await cosmic.click();
  await expect(alice.locator('body')).toHaveAttribute('data-theme', 'cosmic');
  await picture(alice, 'choose-a-theme', { ring: [cosmic] });
  // The Report theme on the same board, with the dialog closed (SPEC-INC-21, 21c).
  await dialog.getByRole('radio', { name: /^Report\b/ }).click();
  await expect(alice.locator('body')).toHaveAttribute('data-theme', 'report');
  // Report is also the pictures' own theme, so the ones after this are in it too.
  await close(alice, 'Close');
  await picture(alice, 'report-theme');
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
  const help = endpoints.getByRole('button', { name: 'Help with Endpoints', exact: true });
  await help.click();
  await expect(endpoints.getByRole('heading', { name: 'Endpoints tab' })).toBeVisible();
  await picture(erin, 'settings-help', { ring: [help] });
  await help.click();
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
