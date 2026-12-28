import { expect, test } from '@playwright/test';
import { stubBackend, type StubEndpoint } from '../support/backend-stub';
import { addGadget, closeConfiguration, configureGadget, createBoard, login, openSettings, saveConfiguration } from '../support/host';

/**
 * INC-00d host parity: every control type library.json uses, and the three
 * Settings tabs, behave the same in every host.
 */

const PLANT_API: StubEndpoint = {
  id: 'ep-plant',
  name: 'Plant API',
  address: 'https://plant.example.com/data',
  description: '',
  tags: [{ facet: '', name: 'bar' }],
  authType: 'none',
};

test('a board icon chosen in Settings shows in the board list', async ({ page }) => {
  await stubBackend(page);
  await login(page);

  await createBoard(page, 'Plant floor', 'factory');

  // The icon is a Material Icons ligature, so its name is the element's text.
  const boardList = page.getByRole('navigation');
  await expect(boardList).toContainText('Plant floor');
  await expect(boardList).toContainText('factory');
});

test('markdown typed in the Text gadget editor renders in its preview', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Notes');
  await addGadget(page, 'Text');

  const panel = await configureGadget(page);
  await panel.getByRole('textbox', { name: 'Markdown' }).fill('Shift report');
  await panel.getByRole('button', { name: 'Heading 1' }).click();

  await expect(panel.getByRole('textbox', { name: 'Markdown' })).toHaveValue('# Shift report');
  await expect(panel.getByRole('region', { name: 'Preview' }).getByRole('heading', { level: 1 })).toHaveText(
    'Shift report'
  );

  await saveConfiguration(page);
  await closeConfiguration(page);
  await expect(page.getByRole('heading', { level: 1, name: 'Shift report' })).toBeVisible();
});

test('an illustration picked for the Illustration gadget is shown on the board', async ({ page }) => {
  await stubBackend(page);
  await login(page);
  await createBoard(page, 'Welcome');
  await addGadget(page, 'Illustration');

  const panel = await configureGadget(page);
  await panel.getByRole('button', { name: 'Choose an illustration' }).click();
  await page.getByRole('button', { name: 'Team', exact: true }).click();
  await expect(panel.getByRole('button', { name: 'Choose an illustration' })).toContainText('Team');

  await saveConfiguration(page);
  await expect(page.locator('img[src$="illustrations/team.svg"]').first()).toBeVisible();
});

test('endpoints can be created, edited, and deleted in Settings', async ({ page }) => {
  const endpoints = await stubBackend(page, [], {
    test: (endpoint) =>
      endpoint.address === 'https://sensors.example.com'
        ? { status: 200, body: { '@type': 'EndpointTest', milliseconds: 12, value: [{ line: 'A', output: 1240 }], shortened: false } }
        : { status: 502, body: { type: 'about:blank', title: 'No answer', status: 502, detail: "The endpoint 'Line sensors' answered 404." } },
  });
  await login(page);

  const dialog = await openSettings(page, 'Endpoints');
  await dialog.getByRole('textbox', { name: 'Name' }).fill('Line sensors');
  await dialog.getByRole('textbox', { name: 'Address' }).fill('https://sensors.example.com/wrong');
  await dialog.getByRole('button', { name: 'Test', exact: true }).click();
  await expect(dialog.getByText("The endpoint 'Line sensors' answered 404.")).toBeVisible();

  await dialog.getByRole('textbox', { name: 'Address' }).fill('https://sensors.example.com');
  await expect(dialog.getByText("The endpoint 'Line sensors' answered 404.")).toHaveCount(0);
  await dialog.getByRole('button', { name: 'Test', exact: true }).click();
  await expect(dialog.getByText('Answered in 12 ms. Can be drawn as it is by: Table.')).toBeVisible();
  await expect(dialog.getByLabel('What the endpoint answered')).toContainText('"output": 1240');
  expect(endpoints).toHaveLength(0);
  await dialog.getByRole('button', { name: 'Add', exact: true }).click();

  const row = dialog.getByRole('row', { name: /Line sensors/ });
  await expect(row).toContainText('https://sensors.example.com');
  expect(endpoints).toHaveLength(1);

  await dialog.getByRole('button', { name: 'Edit Line sensors' }).click();
  await dialog.getByRole('textbox', { name: 'Name' }).fill('Line sensors (east)');
  await dialog.getByRole('button', { name: 'Update', exact: true }).click();
  await expect(dialog.getByRole('row', { name: /Line sensors \(east\)/ })).toBeVisible();

  await dialog.getByRole('button', { name: 'Delete Line sensors (east)' }).click();
  await page.getByRole('dialog', { name: 'Delete Endpoint' }).getByRole('button', { name: 'Delete' }).click();
  await expect(dialog.getByText('No endpoints defined yet.')).toBeVisible();
  expect(endpoints).toHaveLength(0);
});

test("an endpoint's host is approved where its address is typed, and can be taken back", async ({ page }) => {
  const hosts: string[] = [];
  await stubBackend(page, [{ ...PLANT_API, contributed: true }], {
    hosts,
    test: () => ({ status: 400, body: { type: 'about:blank', title: 'Not allowed', status: 400, detail: 'Not one Armature may read.' } }),
  });
  await login(page);

  const dialog = await openSettings(page, 'Endpoints');
  await expect(dialog.getByRole('row', { name: /Plant API/ })).toBeVisible();
  // It came with a capability, so it offers no change.
  await expect(dialog.getByRole('button', { name: /^(Edit|Delete) Plant API$/ })).toHaveCount(0);

  await dialog.getByRole('textbox', { name: 'Address' }).fill('/demo/servers');
  await expect(dialog.getByText('Approved hosts (0)')).toBeVisible();
  await expect(dialog.getByRole('button', { name: /^Approve/ })).toHaveCount(0);

  await dialog.getByRole('textbox', { name: 'Address' }).fill('http://10.0.0.9/');
  await dialog.getByRole('button', { name: 'Approve 10.0.0.9' }).click();
  await expect(dialog.getByText("'10.0.0.9' is not public.", { exact: true })).toBeVisible();

  await dialog.getByRole('textbox', { name: 'Address' }).fill('https://sensors.example.com/v2');
  await expect(dialog.getByText(/is not public/)).toHaveCount(0);
  await dialog.getByRole('button', { name: 'Test', exact: true }).click();
  await expect(dialog.getByText('Not one Armature may read.')).toBeVisible();
  await dialog.getByRole('button', { name: 'Approve sensors.example.com' }).click();
  await expect(dialog.getByText('Approved hosts (1)')).toBeVisible();
  await expect(dialog.getByRole('button', { name: /^Approve/ })).toHaveCount(0);
  await expect(dialog.getByText('Not one Armature may read.')).toHaveCount(0);
  expect(hosts).toEqual(['sensors.example.com']);

  await dialog.getByText('Approved hosts (1)').click();
  await dialog.getByRole('button', { name: 'Remove sensors.example.com' }).click();
  await expect(dialog.getByRole('button', { name: 'Approve sensors.example.com' })).toBeVisible();
  expect(hosts).toEqual([]);
});

test('someone who may not change endpoints sees them without a form', async ({ page }) => {
  await stubBackend(page, [PLANT_API], { canChange: false });
  await login(page);

  const dialog = await openSettings(page, 'Endpoints');
  await expect(dialog.getByRole('row', { name: /Plant API/ })).toBeVisible();
  await expect(dialog.getByText(/Your organization's administrator defines them/)).toBeVisible();
  await expect(dialog.getByRole('textbox', { name: 'Address' })).toHaveCount(0);
  await expect(dialog.getByRole('button', { name: /^(Edit|Delete) Plant API$/ })).toHaveCount(0);
});

test("a gadget's data source is picked from the datasets it can draw", async ({ page }) => {
  const dataset = { endpoint: { id: 'ep-plant' }, select: '', columns: [], summarize: null };
  await stubBackend(page, [PLANT_API], {
    datasets: [
      { ...dataset, id: 'ds-status', name: 'Machines by status', shape: 'points' },
      { ...dataset, id: 'ds-count', name: 'Machines', shape: 'statistic' },
    ],
  });
  await login(page);
  await createBoard(page, 'Throughput');
  await addGadget(page, 'Bar Chart');

  let panel = await configureGadget(page);
  await panel.getByRole('button', { name: 'Data source: Manual' }).click();
  await expect(page.getByRole('menuitem', { name: 'Machines by status' })).toBeVisible();
  await expect(page.getByRole('menuitem', { name: 'Machines', exact: true })).toHaveCount(0);
  await page.getByRole('menuitem', { name: 'Machines by status' }).click();
  await expect(panel.getByRole('button', { name: 'Data source: Machines by status' })).toBeVisible();
  await saveConfiguration(page);
  await closeConfiguration(page);

  panel = await configureGadget(page);
  await expect(panel.getByRole('button', { name: 'Data source: Machines by status' })).toBeVisible();
});
