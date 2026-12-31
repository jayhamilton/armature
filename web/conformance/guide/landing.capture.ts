import { mkdirSync, renameSync, writeFileSync } from 'node:fs';
import { expect, test } from '@playwright/test';
import { REPO } from './support';

/**
 * The main README's moving picture: the user guide's landing page plays its three questions on one board (the hero in
 * docs/site/src/landing/Hero.jsx). GitHub runs no script in a README, so the hero is recorded here, once in the light
 * theme and once in the dark one, and the Doc pictures workflow turns each video into docs/readme/landing-<theme>.gif.
 *
 * ARMATURE_GUIDES_URL is the guides site to record: the site built from this branch and served, or the published one.
 * Next to each video goes a <theme>.json with the second the first question starts, the second the last answer has
 * settled, and the box the stage takes on the page, so the workflow can trim and crop it.
 */
const GUIDES = process.env.ARMATURE_GUIDES_URL ?? 'http://localhost:3000/armature/';
const VIDEOS = `${REPO}/docs/readme/landing-video`;
/** Wide enough for the stage's whole scene (at most 1180 px) with a little of its blue on each side. */
const VIEWPORT = { width: 1240, height: 1100 };
const SCALE = 2;

for (const theme of ['light', 'dark'] as const) {
  test(`landing animation, ${theme}`, async ({ browser }) => {
    test.setTimeout(120_000);
    mkdirSync(VIDEOS, { recursive: true });
    const context = await browser.newContext({
      viewport: VIEWPORT,
      deviceScaleFactor: SCALE,
      colorScheme: theme,
      reducedMotion: 'no-preference',
      recordVideo: { dir: VIDEOS, size: { width: VIEWPORT.width * SCALE, height: VIEWPORT.height * SCALE } },
    });
    // Docusaurus keeps the reader's choice of theme here.
    await context.addInitScript((chosen) => localStorage.setItem('theme', chosen), theme);
    const recording = Date.now();
    const page = await context.newPage();
    const seconds = () => (Date.now() - recording) / 1000;

    await page.goto(GUIDES);
    const stage = page.getByRole('group', { name: 'Who is asking' }).locator('xpath=..');
    // The hero marks its stage ready as the first question starts to appear.
    await page.waitForFunction(() => document.querySelector('[data-ready]') !== null, undefined, { polling: 'raf', timeout: 30_000 });
    const start = Math.max(0, seconds() - 0.2);
    await page.mouse.move(2, VIEWPORT.height - 2);

    // The stage keeps its size from one question to the next; its box is read through the run all the same.
    let box = (await stage.boundingBox())!;
    const replay = page.getByRole('button', { name: 'Replay' });
    while (!(await replay.isVisible())) {
      const now = (await stage.boundingBox())!;
      const right = Math.max(box.x + box.width, now.x + now.width);
      const bottom = Math.max(box.y + box.height, now.y + now.height);
      box = { x: Math.min(box.x, now.x), y: Math.min(box.y, now.y), width: 0, height: 0 };
      box.width = right - box.x;
      box.height = bottom - box.y;
      expect(seconds() - start, 'the three questions play within a minute').toBeLessThan(60);
      await page.waitForTimeout(250);
    }
    await page.waitForTimeout(3000); // the last board, read before the picture starts again
    const end = seconds();
    expect(box.y + box.height, 'the whole stage is on screen').toBeLessThanOrEqual(VIEWPORT.height);

    const video = page.video()!;
    await context.close(); // writes the video
    renameSync(await video.path(), `${VIDEOS}/${theme}.webm`);
    const crop = {
      x: Math.round(box.x * SCALE), y: Math.round(box.y * SCALE),
      width: Math.round(box.width * SCALE), height: Math.round(box.height * SCALE),
    };
    writeFileSync(`${VIDEOS}/${theme}.json`, JSON.stringify({ start, end, crop }, null, 2));
  });
}
