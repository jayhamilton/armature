import { readFileSync } from 'node:fs';
import { dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { expect, test, type Browser, type BrowserContextOptions, type Locator, type Page } from '@playwright/test';

/** What the pictures of the user guide and of the hosts' READMEs share (see README.md here). */
export const BACKEND = process.env.ARMATURE_E2E_BACKEND ?? 'http://localhost:8080';
export const REPO = `${dirname(fileURLToPath(import.meta.url))}/../../..`;

/**
 * A page with the app in the Report theme, the default, as the pictures show it (SPEC-INC-21, 21e): the hosts keep the
 * choice in this browser (ThemeService's armatureTheme, SPEC-INC-17), and the backend's sign in form follows the
 * device's setting, light like Report.
 */
export async function picturePage(browser: Browser, options: BrowserContextOptions = {}): Promise<Page> {
  const context = await browser.newContext({ ...test.info().project.use, ...options, colorScheme: 'light' });
  await context.addInitScript(() => localStorage.setItem('armatureTheme', 'report'));
  return context.newPage();
}

export const scenario = (step: string) => fetch(`${BACKEND}/demo/scenario/${step}`, { method: 'POST' });

/**
 * Saves a picture at this path (a .png, or a .jpg as the hosts' READMEs use), with a ring around the control the
 * page's text is about.
 */
export async function pictureAt(page: Page, path: string, { ring = [] }: { ring?: Locator[] } = {}): Promise<void> {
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
  const jpeg = path.endsWith('.jpg');
  await page.screenshot({ path, animations: 'disabled', ...(jpeg ? { type: 'jpeg' as const, quality: 88 } : {}) });
  await page.evaluate(() => document.querySelectorAll('.guide-ring').forEach((mark) => mark.remove()));
}

export async function signedIn(browser: Browser, email: string, on?: (page: Page) => Promise<void>,
  options: BrowserContextOptions = {}): Promise<Page> {
  const page = await picturePage(browser, options);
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
export async function reply(page: Page, words: string, componentType: string, resource: { id: string; href: string }): Promise<void> {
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

/** Has the assistant's next reply say these words and list these sections of the guides on a Sources card. */
export async function helpReply(page: Page, words: string, sources: { cited: unknown[]; read: unknown[]; invalidLinks: string[] }): Promise<void> {
  const events = [
    { type: 'RUN_STARTED', threadId: 't', runId: 'r' },
    { type: 'TEXT_MESSAGE_START', messageId: 'm' },
    { type: 'TEXT_MESSAGE_CONTENT', messageId: 'm', delta: words },
    { type: 'TEXT_MESSAGE_END', messageId: 'm' },
    { type: 'CUSTOM', name: 'ui-part', value: { id: 1, text: null, type: 'component', componentType: 'help-sources', payload: JSON.stringify(sources) } },
    { type: 'RUN_FINISHED', threadId: 't', runId: 'r' },
  ];
  await page.unroute('**/api/agent/chat');
  await page.route('**/api/agent/chat', (route) => route.fulfill({
    status: 200, contentType: 'text/event-stream', body: events.map((event) => `data:${JSON.stringify(event)}\n\n`).join(''),
  }));
}

export async function csrf(page: Page): Promise<Record<string, string>> {
  const token = (await page.context().cookies()).find((cookie) => cookie.name === 'XSRF-TOKEN')?.value;
  return token ? { 'X-XSRF-TOKEN': token } : {};
}

/** A gadget as the library makes it, reading one of the demo capabilities' data views. */
export function gadget(type: string, title: string, column: number, capability: string, view: number, values: Record<string, unknown> = {}) {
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
export interface Entry { componentType: string; propertyPages: { properties: { key: string; value: unknown }[] }[] }
