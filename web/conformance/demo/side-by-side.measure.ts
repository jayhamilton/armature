import { mkdirSync, readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { expect, test, type Locator, type Page } from '@playwright/test';
import { stubBackend } from '../support/backend-stub';

/**
 * The side by side demo (SPEC-INC-10, 10e): one person, one question, measured in both worlds.
 *
 * Alice, the operations manager at Acme Corp, asks: "Why was my bill higher this month, and is it related to last
 * week's hosting slowdown?" In the traditional world she opens four portals; in Armature she asks once.
 *
 * Every step goes through a {@link Journey}, which counts clicks, fields typed, screens, and distinct UIs, times the
 * run, and estimates a person's time with the keystroke level model (Card, Moran, and Newell): each click a mental
 * preparation, a point, and a press; each field a mental preparation, a click into it, and its keystrokes. Waiting
 * for the system is not in the estimate: the backend is stubbed with the mock services' own data on both sides, and
 * Armature's answer comes from a scripted assistant, so a real model's time to answer is not measured (decision 10).
 */

const QUESTION = "Why was my bill higher this month, and is it related to last week's slowdown?";
const EMAIL = 'alice@example.com';
const PASSWORD = 'armature-demo';
const HERE = dirname(fileURLToPath(import.meta.url));
const REPO = `${HERE}/../../..`;
const PORTALS = process.env.ARMATURE_PORTALS_URL ?? 'http://localhost:4400';

/** Keystroke level model operators, in seconds. */
const KLM = { mental: 1.35, point: 1.1, press: 0.2, home: 0.4, keystroke: 0.28 };

class Journey {
  clicks = 0;
  fields = 0;
  keystrokes = 0;
  readonly screens: string[] = [];
  readonly uis = new Set<string>();
  /** Steps a person takes that the stubbed run skips, counted so neither world gets them for free. */
  readonly counted: string[] = [];
  private started = 0;
  private ended = 0;

  constructor(readonly page: Page) {}

  begin(): void {
    this.started = performance.now();
  }

  end(): void {
    this.ended = performance.now();
  }

  /** A screen the person has to read or find their way around. */
  screen(ui: string, name: string): void {
    this.uis.add(ui);
    this.screens.push(`${ui}: ${name}`);
  }

  async click(target: Locator): Promise<void> {
    this.clicks++;
    await target.click();
  }

  async type(target: Locator, text: string): Promise<void> {
    this.fields++;
    this.keystrokes += text.length;
    await target.fill(text);
  }

  /** Counts a sign in form the run does not show, as if the person filled it. */
  countSignInForm(ui: string, fields: string[]): void {
    this.screen(ui, 'sign in form (counted, not shown in the run)');
    this.counted.push(`${ui}: a sign in form with ${fields.length} fields and its button`);
    for (const value of fields) {
      this.fields++;
      this.keystrokes += value.length;
    }
    this.clicks++;
  }

  result() {
    const estimate = this.clicks * (KLM.mental + KLM.point + KLM.press)
      + this.fields * (KLM.home + KLM.mental + KLM.point + KLM.press)
      + this.keystrokes * KLM.keystroke;
    return {
      clicks: this.clicks,
      fieldsTyped: this.fields,
      keystrokes: this.keystrokes,
      screens: this.screens.length,
      distinctUis: this.uis.size,
      uis: [...this.uis],
      steps: this.screens,
      countedNotRun: this.counted,
      automatedSeconds: Number(((this.ended - this.started) / 1000).toFixed(2)),
      estimatedPersonSeconds: Number(estimate.toFixed(1)),
    };
  }
}

/** The mock services' data at the scenario's "billed" step, as `GET /demo/...` answers it. */
function demoData(name: string): string {
  return readFileSync(`${HERE}/../fixtures/demo/${name}.json`, 'utf8');
}

async function serveMockServices(page: Page): Promise<void> {
  await page.route('**/demo/**', (route) => {
    const path = new URL(route.request().url()).pathname.replace('/demo/', '').replace(/\/$/, '');
    const file = path.replace('/', '-');
    return route.fulfill({ status: 200, contentType: 'application/json', body: demoData(file) });
  });
}

function nonBlankLines(path: string): number {
  return readFileSync(path, 'utf8').split('\n').filter((line) => line.trim() !== '').length;
}

/** What it takes to put a service in front of a customer: its portal's code, or its manifest. */
function codeToAddAService() {
  const services = [
    { service: 'Hosting', portal: 'hosting', capability: 'hosting' },
    { service: 'Traffic', portal: 'traffic', capability: 'traffic' },
    { service: 'Servers', portal: 'servers', capability: 'servers' },
    { service: 'Billing', portal: 'billing', capability: 'billing' },
  ];
  return services.map(({ service, portal, capability }) => {
    const portalDir = `${REPO}/web/hosts/portals/${portal}`;
    const portalFiles = readdirSync(portalDir).map((file) => `${portalDir}/${file}`);
    const manifestPath = `${REPO}/capabilities/${capability}/manifest.json`;
    const manifest = JSON.parse(readFileSync(manifestPath, 'utf8')) as { contributes?: Record<string, unknown> };
    const contributes = Object.fromEntries(Object.entries(manifest.contributes ?? {}).map(([kind, value]) =>
      [kind, Array.isArray(value) ? value.length : value && typeof value === 'object' ? Object.keys(value).length : 1]));
    return {
      service,
      portal: { files: portalFiles.length, lines: portalFiles.reduce((sum, file) => sum + nonBlankLines(file), 0),
        languages: ['TypeScript', 'HTML', 'CSS'], gives: 'one portal, seen only by people who open it' },
      manifest: { files: 1, lines: nonBlankLines(manifestPath), languages: ['JSON'], contributes,
        gives: 'gadgets, data views, and the rest above, in every Armature host, to the assistant, to A2A peers, and on every channel' },
    };
  });
}

const measured: Record<string, unknown> = {};

test.describe.serial('the side by side demo', () => {
  test('in the traditional world, Alice opens four portals', async ({ page }) => {
    await serveMockServices(page);
    const journey = new Journey(page);
    journey.begin();

    // Billing: why is the bill higher?
    await page.goto(`${PORTALS}/billing/`);
    journey.screen('Billing Center', 'sign in');
    await journey.type(page.getByRole('textbox', { name: 'User ID' }), EMAIL);
    await journey.type(page.getByLabel('Password'), PASSWORD);
    await journey.click(page.getByRole('button', { name: 'Sign in securely' }));
    journey.screen('Billing Center', 'home');
    await journey.click(page.getByRole('button', { name: 'Statements' }));
    journey.screen('Billing Center', 'statements');
    await journey.click(page.getByRole('button', { name: 'Statement 2026-12' }));
    journey.screen('Billing Center', 'statement 2026-12');
    await expect(page.getByRole('table', { name: 'Charges' })).toContainText('Extra servers');

    // Traffic: what made it need more servers?
    await page.goto(`${PORTALS}/traffic/`);
    journey.screen('Traffic Insights', 'log in');
    await journey.type(page.getByRole('textbox', { name: 'Username' }), EMAIL);
    await journey.type(page.getByLabel('Password'), PASSWORD);
    await journey.click(page.getByRole('button', { name: 'Log in' }));
    journey.screen('Traffic Insights', 'sites');
    await journey.click(page.getByRole('tab', { name: 'Visitors' }));
    journey.screen('Traffic Insights', 'visitors');
    await expect(page.getByRole('table', { name: 'Visitors by day' })).toContainText('21.7');

    // Hosting: when was the slowdown?
    await page.goto(`${PORTALS}/hosting/`);
    journey.screen('Hosting Status', 'sign in');
    await journey.type(page.getByRole('textbox', { name: 'Email' }), EMAIL);
    await journey.type(page.getByLabel('Password'), PASSWORD);
    await journey.click(page.getByRole('button', { name: 'Sign in' }));
    journey.screen('Hosting Status', 'overview');
    await journey.click(page.getByRole('button', { name: 'Incidents' }));
    journey.screen('Hosting Status', 'incidents');
    await expect(page.getByRole('table', { name: 'Incidents' })).toContainText('2026-12-08T09:12:00Z');

    // Servers: did scaling add any?
    await page.goto(`${PORTALS}/servers/`);
    journey.screen('Server Manager', 'welcome');
    await journey.type(page.getByRole('textbox', { name: 'Account email' }), EMAIL);
    await journey.type(page.getByLabel('Password'), PASSWORD);
    await journey.click(page.getByRole('button', { name: 'Continue' }));
    journey.screen('Server Manager', 'servers');
    await journey.click(page.getByRole('button', { name: 'Web server 3' }));
    journey.screen('Server Manager', 'web server 3');
    await expect(page.getByLabel('Web server 3')).toContainText('Added Dec 8 to 9');

    journey.end();
    measured.portals = journey.result();
    expect(journey.uis.size).toBe(4);
  });

  test('in Armature, Alice asks once', async ({ page }) => {
    await stubBackend(page);
    await scriptedAnswer(page);
    const journey = new Journey(page);
    journey.begin();

    await page.goto('/');
    journey.screen('Armature', 'sign in');
    await journey.click(page.getByRole('button', { name: 'Login' }));
    // The stub signs in at once; live, Login opens Armature's own sign in page, one form like a portal's.
    journey.countSignInForm('Armature', [EMAIL, PASSWORD]);
    await expect(page.getByRole('button', { name: 'Settings', exact: true })).toBeVisible();
    journey.screen('Armature', 'boards');
    // The panel may already be open; when it is not, opening it is one more click.
    const openAssistant = page.getByRole('button', { name: 'Open assistant' });
    if (await openAssistant.isVisible()) await journey.click(openAssistant);
    await expect(page.getByRole('textbox', { name: 'Ask the dashboard' })).toBeVisible();
    await journey.type(page.getByRole('textbox', { name: 'Ask the dashboard' }), QUESTION);
    await journey.click(page.getByRole('button', { name: 'Send message' }));
    journey.screen('Armature', 'the answer and its proposed board');
    await expect(page.getByText(/USD 84.50 more than usual/)).toBeVisible();
    const card = page.getByTestId('board-composition');
    await expect(card.getByRole('listitem')).toHaveCount(5);
    await journey.click(card.getByRole('button', { name: 'Apply' }));
    await expect(card).toContainText('Applied');

    journey.end();
    measured.armature = journey.result();
    expect(journey.uis.size).toBe(1);
  });

  test.afterAll(() => {
    const result = {
      '@type': 'DemoMeasurement',
      persona: 'Alice, operations manager at Acme Corp (demo user alice@example.com)',
      question: QUESTION,
      measuredAt: new Date().toISOString(),
      method: 'Playwright drives both journeys against the mock services\' data at the scenario\'s "billed" step; '
        + 'person time is the keystroke level model (mental 1.35 s, point 1.1 s, press 0.2 s, home 0.4 s, '
        + 'keystroke 0.28 s), without waiting for the system; Armature\'s answer is scripted, so a real model\'s '
        + 'time to answer is not included.',
      ...measured,
      codeToAddAService: codeToAddAService(),
    };
    const target = process.env.ARMATURE_DEMO_OUTPUT ?? `${HERE}/../test-results/demo-measurements.json`;
    mkdirSync(dirname(target), { recursive: true });
    writeFileSync(target, `${JSON.stringify(result, null, 2)}\n`);
  });
});

/**
 * The assistant's answer, as the backend streams it with a model that composes the scenario's board; and the board
 * composition it proposes, which applies through its own link.
 */
async function scriptedAnswer(page: Page): Promise<void> {
  const events = JSON.parse(readFileSync(`${HERE}/../fixtures/agui/compose-scenario.json`, 'utf8')) as unknown[];
  await page.route('**/api/agent/chat', (route) => route.fulfill({
    status: 200,
    contentType: 'text/event-stream',
    body: events.map((event) => `data:${JSON.stringify(event)}\n\n`).join(''),
  }));
  let state = 'PROPOSED';
  const href = '/boardComposition/c-scenario';
  await page.route(`**${href}**`, async (route) => {
    if (route.request().method() === 'POST' && route.request().url().endsWith('/apply')) state = 'APPLIED';
    await route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({
        id: 'c-scenario', href, '@type': 'BoardComposition', state, newBoard: true,
        proposal: { title: 'December bill and the slowdown' },
        changes: [
          { op: 'retitleBoard', from: null, to: 'December bill and the slowdown' },
          { op: 'addGadget', gadget: 'g1', title: 'Charges this month' },
          { op: 'addGadget', gadget: 'g2', title: 'Site speed' },
          { op: 'addGadget', gadget: 'g3', title: 'Visitors by day' },
          { op: 'addGadget', gadget: 'g4', title: 'Server scaling' },
        ],
        _links: state === 'PROPOSED'
          ? { self: { href }, 'arm:apply': { href: `${href}/apply`, title: 'Apply' }, 'arm:reject': { href: `${href}/reject`, title: 'Reject' } }
          : { self: { href }, 'arm:undo': { href: `${href}/undo`, title: 'Undo' } },
      }),
    });
  });
}
