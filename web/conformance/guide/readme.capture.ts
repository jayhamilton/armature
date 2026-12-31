import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { expect, test, type Locator, type Page } from '@playwright/test';
import { addGadget, openSettings } from '../support/host';
import { callTool } from '../support/mcp';
import { BACKEND, REPO, csrf, gadget, pictureAt, reply, signedIn, type Entry } from './support';

/**
 * The pictures in the web hosts' READMEs (web/hosts/<host>/documentation), taken from the running host in dark mode
 * against the demo backend, as the user guide's are (see README.md here). ARMATURE_GUIDE_HOST says which host is
 * running: the React README shows two of them, the Angular README all of them. As in the user guide, only the
 * assistant's words are scripted; the boards, their data, and the answer are the backend's own.
 */
const HOST = process.env.ARMATURE_GUIDE_HOST === 'angular' ? 'angular' : 'react';
const IMAGES = `${REPO}/web/hosts/${HOST}/documentation`;
const OVERVIEW = 'Operations overview';
const NOTES = 'Team notes';

test.describe.configure({ mode: 'serial' });
let alice: Page;

const picture = (page: Page, name: string, options?: { ring?: Locator[] }) => pictureAt(page, `${IMAGES}/${name}.jpg`, options);
const angularOnly = () => test.skip(HOST !== 'angular', 'the React README shows only the board and its layouts');
const close = (page: Page, name: string) => page.getByRole('button', { name, exact: true }).click();
const openBoard = (title: string) => alice.getByRole('navigation', { name: 'Boards' }).getByText(title).first().click();
/** The buttons of the gadgets on the board, in the order the board shows them. */
const onBoard = (name: string) => alice.locator('.board-row').getByRole('button', { name, exact: true });

/** A library gadget with typed in values, needing no service. */
function manual(type: string, title: string, column: number, values: Record<string, unknown>) {
  const library = JSON.parse(readFileSync(`${REPO}/web/hosts/react/public/assets/api/library.json`, 'utf8')) as Entry[];
  const entry = structuredClone(library.find((one) => one.componentType === type)!);
  for (const page of entry.propertyPages) {
    for (const property of page.properties) {
      const set = { ...values, title }[property.key as string];
      if (set !== undefined) property.value = set;
      if (property.key === 'subtitle') property.value = values.subtitle ?? '';
    }
  }
  return { '@type': type, title, column, properties: { gadget: { ...entry, title, subtitle: values.subtitle ?? '' } } };
}

/** Makes a board for Alice the way the assistant does: a proposed board, applied. */
async function board(proposal: object): Promise<void> {
  const post = async (href: string, data?: unknown) => {
    const answered = await alice.request.post(href, { ...(data ? { data } : {}), headers: await csrf(alice) });
    expect(answered.ok(), await answered.text()).toBe(true);
    return answered.json();
  };
  const made = await post('/boardComposition', { proposal });
  await post(`${made.href}/apply`);
}

test.beforeAll(async ({ browser }) => {
  mkdirSync(IMAGES, { recursive: true });
  alice = await signedIn(browser, 'alice@example.com');
  await board({
    title: OVERVIEW,
    rows: [
      { structure: 'three_col_equal', gadgets: [
        gadget('StatisticComponent', 'Site speed', 0, 'hosting', 0),
        manual('StatisticComponent', 'On-time delivery', 1, {
          subtitle: 'This week', statValue: '97.8%', statLabel: 'Orders shipped on time', statChange: '+0.6%', statIcon: 'local_shipping', statTheme: 'success' }),
        manual('StatisticComponent', 'Units shipped', 2, {
          subtitle: 'This week', statValue: '3,735', statLabel: 'Across all lines', statChange: '+4.1%', statIcon: 'inventory_2' }),
      ] },
      { structure: 'two_col_equal', gadgets: [
        gadget('TableComponent', 'Servers', 0, 'servers', 0),
        gadget('BarChartComponent', 'Charges by service (USD)', 1, 'billing', 0),
      ] },
    ],
  });
  await board({
    title: NOTES,
    rows: [
      { structure: 'two_col_equal', gadgets: [
        manual('IllustrationComponent', 'Welcome', 0, { illustration: 'team', altText: 'People working together', size: 'large' }),
        manual('TextComponent', 'This week', 1, {
          content: '## This week\n\nThe **December sale** ends on Friday. Hosting costs are up while two extra servers run.\n\n'
            + '- Check the bill on Monday\n- Review the support queue\n\n> Ask the assistant for anything that is not on a board.' }),
      ] },
    ],
  });
  await alice.reload();
  await openBoard(OVERVIEW);
  await expect(alice.getByText('Charges by service (USD)').first()).toBeVisible();
  await alice.getByRole('button', { name: 'Layout', exact: true }).click();
  await alice.getByRole('button', { name: 'Full', exact: true }).click();
  await close(alice, 'Close board layouts panel');
});

test('a board, and its layouts', async () => {
  await picture(alice, 'dashboard-overview');
  await alice.getByRole('button', { name: 'Layout', exact: true }).click();
  await picture(alice, 'board-layouts-panel');
  await close(alice, 'Close board layouts panel');
});

test('boards: switching, settings, and icons', async () => {
  angularOnly();
  await picture(alice, 'board-navigation', { ring: [alice.getByRole('navigation', { name: 'Boards' })] });
  const dialog = await openSettings(alice, 'Boards');
  await picture(alice, 'board-configuration');
  await dialog.getByRole('button', { name: 'Choose an icon' }).click();
  await picture(alice, 'icon-picker');
  await alice.keyboard.press('Escape');
  await close(alice, 'Close');
  await expect(dialog).toBeHidden();
});

test('the gadget library, open and collapsed', async () => {
  angularOnly();
  await alice.getByRole('button', { name: 'Add gadget', exact: true }).click();
  await expect(alice.getByRole('button', { name: 'Add Bar Chart', exact: true })).toBeVisible();
  await picture(alice, 'gadget-library');
  await alice.getByRole('button', { name: 'Collapse gadget library panel' }).click();
  await picture(alice, 'gadget-library-minimal');
  await alice.getByRole('button', { name: 'Expand gadget library panel' }).click(); // it stays as it was left
  await close(alice, 'Close gadget library panel');
});

test('configuring a gadget, and its help', async () => {
  angularOnly();
  await onBoard('Configure').last().click();
  await expect(alice.getByRole('tabpanel', { name: 'Configuration' })).toBeVisible();
  await picture(alice, 'gadget-configuration');
  await close(alice, 'Close configuration panel');
  await onBoard('Help').last().click();
  await expect(alice.getByRole('button', { name: 'Close help panel' })).toBeVisible();
  await picture(alice, 'help-panel');
  await close(alice, 'Close help panel');
});

test('the assistant', async () => {
  angularOnly();
  const made = await callTool(alice, BACKEND, 'answer_with_gadget', { question: 'How are my servers?', view: 'servers', title: 'My servers' });
  const href = made.answer as string;
  await reply(alice, 'Your three servers are running. The two that scaling added for the sale have been removed.', 'answer', { id: href.split('/').pop()!, href });
  await alice.getByRole('button', { name: 'Open assistant' }).click();
  await alice.getByRole('textbox', { name: 'Ask the dashboard' }).fill('How are my servers?');
  await close(alice, 'Send message');
  await expect(alice.getByRole('button', { name: 'Pin to board' })).toBeVisible();
  await picture(alice, 'agentic-panel');
  await close(alice, 'Close assistant');
});

test('pausing editing', async () => {
  angularOnly();
  await alice.getByRole('button', { name: 'More board actions' }).click();
  await alice.getByRole('menuitem', { name: 'Pause editing' }).click();
  await expect(alice.getByRole('button', { name: 'Resume editing' })).toBeVisible();
  await picture(alice, 'editing-paused');
  await alice.getByRole('button', { name: 'Resume editing' }).click();
});

test('the illustration and text gadgets', async () => {
  angularOnly();
  await openBoard(NOTES);
  await expect(alice.locator('.board-row').getByText('This week').first()).toBeVisible();
  await picture(alice, 'illustration-gadget');
  await onBoard('Configure').last().click();
  const insert = alice.getByRole('button', { name: 'Insert illustration' });
  await expect(insert).toBeVisible();
  await picture(alice, 'markdown-editor');
  await insert.click();
  await picture(alice, 'insert-illustration');
  await alice.keyboard.press('Escape');
  // Nothing was changed; if the panel will not close with its button, a reload leaves it.
  await alice.getByRole('button', { name: 'Close configuration panel', exact: true }).click({ timeout: 3000 })
    .catch(() => alice.reload());
  await openBoard(OVERVIEW);
});

test('application settings, and the theme', async () => {
  angularOnly();
  const dialog = await openSettings(alice, 'Application');
  await picture(alice, 'application-configuration');
  const help = dialog.getByRole('button', { name: 'Help with Application', exact: true });
  await help.click();
  await expect(dialog.getByRole('heading', { name: 'Application tab' })).toBeVisible();
  await picture(alice, 'settings-help', { ring: [help] });
  await help.click();
  await close(alice, 'Close');
  await expect(dialog).toBeHidden();
  await alice.getByRole('button', { name: 'Account' }).click();
  await alice.getByRole('menuitem', { name: 'Appearance' }).click();
  const appearance = alice.getByRole('dialog', { name: 'Appearance' });
  const chosen = appearance.getByRole('radio', { name: /^Report\b/ });
  await expect(chosen).toHaveAttribute('aria-checked', 'true');
  await picture(alice, 'appearance', { ring: [chosen] });
  await appearance.getByRole('button', { name: 'Close' }).click();
});

/**
 * The README's moving picture: Bob, who has no boards yet, from the empty board to a gadget on it. Playwright records
 * a video from the sign in on; the workflow turns it into documentation/quick-start.gif, starting at the second
 * written to quick-start.start, once Bob is in.
 */
test('quick start', async ({ browser }) => {
  angularOnly();
  const videos = `${IMAGES}/quick-start-video`;
  const recording = Date.now();
  const page = await signedIn(browser, 'bob@example.com', undefined, { recordVideo: { dir: videos, size: { width: 1440, height: 900 } } });
  await page.mouse.move(2, 890);
  await page.waitForTimeout(800);
  writeFileSync(`${videos}/quick-start.start`, String((Date.now() - recording) / 1000));
  await page.waitForTimeout(2500); // the empty board, read
  const dialog = await openSettings(page, 'Boards');
  await dialog.getByRole('textbox', { name: 'Title' }).pressSequentially('Operations', { delay: 60 });
  await page.waitForTimeout(600);
  await dialog.getByRole('button', { name: 'Add', exact: true }).click();
  await expect(dialog).toBeHidden();
  await page.waitForTimeout(1500);
  await addGadget(page, 'Bar Chart');
  await page.mouse.move(2, 890);
  await page.waitForTimeout(3000); // the chart, drawn
  await page.context().close(); // writes the video
});
