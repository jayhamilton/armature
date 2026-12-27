import { expect, test } from '@playwright/test';
import { stubBackend, type StubDataset, type StubEndpoint } from '../support/backend-stub';
import { login, openSettings } from '../support/host';

/**
 * INC-14b: a dataset is made by picking from what a service answers, in one element both hosts share
 * (`armature-dataset-editor`). What a definition gives is computed by the backend (DatasetApiTest); here the
 * preview is a stand in, so this checks what the person sees and what is saved.
 */

const TICKETS: StubEndpoint = {
  id: 'ep-tickets',
  name: 'Tickets',
  address: 'https://tickets.example.com',
  description: '',
  tags: [],
  authType: 'none',
};

const ANSWER = {
  total: 3,
  issues: [
    { key: 'A-1', status: { name: 'Open' }, points: 2 },
    { key: 'A-2', status: { name: 'Open' }, points: 1 },
    { key: 'A-3', status: { name: 'Done' }, points: 5 },
  ],
};

/** What the backend would make of each definition this test picks. */
function preview(definition: Record<string, any>) {
  if (definition.path !== '/issues') {
    return { status: 502, body: { type: 'about:blank', title: 'No answer', status: 502, detail: "The endpoint 'Tickets' answered 404." } };
  }
  const value = definition.summarize
    ? [{ name: 'Open', value: 2 }, { name: 'Done', value: 1 }]
    : definition.columns.length > 0
      ? ANSWER.issues.map(({ key, status }) => ({ Ticket: key, status: status.name }))
      : ANSWER;
  return { status: 200, body: { '@type': 'DatasetPreview', milliseconds: 9, answer: ANSWER, value, shortened: false } };
}

test('a dataset is made, changed, and deleted by picking from what a service answers', async ({ page }) => {
  const datasets: StubDataset[] = [];
  await stubBackend(page, [TICKETS], { datasets, preview });
  await login(page);
  const dialog = await openSettings(page, 'Datasets');
  await expect(dialog.getByText('No datasets yet.')).toBeVisible();

  // The only endpoint is chosen already. A service that refuses says why.
  await dialog.getByRole('button', { name: 'Read', exact: true }).click();
  await expect(dialog.getByRole('alert')).toHaveText("The endpoint 'Tickets' answered 404.");
  await dialog.getByRole('textbox', { name: 'Path (optional)' }).fill('/issues');
  await expect(dialog.getByRole('alert')).toHaveCount(0);
  await dialog.getByRole('button', { name: 'Read', exact: true }).click();

  // Rows: the fields come from the answer, with one of their values.
  await expect(dialog.getByRole('checkbox', { name: 'status › name (Open)' })).toBeChecked();
  await dialog.getByRole('checkbox', { name: 'points (2)' }).uncheck();
  await dialog.getByRole('textbox', { name: 'Title of key' }).fill('Ticket');
  await dialog.getByRole('textbox', { name: 'Title of key' }).blur();
  await expect(dialog.getByRole('group', { name: 'Preview' }).getByRole('cell', { name: 'A-3' })).toBeVisible();

  // A chart: how many of each.
  await dialog.getByRole('combobox', { name: 'What to show' }).selectOption({ label: 'How many rows there are of each…' });
  await dialog.getByRole('combobox', { name: 'Of each' }).selectOption({ label: 'status › name (Open)' });
  await expect(dialog.getByText(/only the page this reads is counted/)).toBeVisible();
  await expect(dialog.getByRole('group', { name: 'Preview' }).locator('canvas')).toBeVisible();
  await dialog.getByRole('combobox', { name: 'Preview as' }).selectOption('Table');
  await expect(dialog.getByRole('group', { name: 'Preview' }).getByRole('cell', { name: 'Done' })).toBeVisible();

  const save = dialog.getByRole('button', { name: 'Save dataset' });
  await expect(save).toBeDisabled();
  await dialog.getByRole('textbox', { name: 'Name', exact: true }).fill('Tickets by status');
  await save.click();
  const row = dialog.getByRole('row', { name: /Tickets by status/ });
  await expect(row).toContainText('How many rows of each status › name');
  await expect(row).toContainText('Bar Chart');
  expect(datasets).toMatchObject([
    {
      name: 'Tickets by status',
      endpoint: { id: 'ep-tickets' },
      path: '/issues',
      select: '/issues',
      columns: [],
      summarize: { measure: 'count', by: '/status/name' },
      shape: 'points',
      pollSeconds: 60,
    },
  ]);

  // Changing it starts from what was picked.
  await dialog.getByRole('button', { name: 'Edit Tickets by status' }).click();
  await expect(dialog.getByRole('combobox', { name: 'What to show' })).toHaveValue('count-by');
  await expect(dialog.getByRole('combobox', { name: 'Of each' })).toHaveValue('/status/name');
  await dialog.getByRole('combobox', { name: 'What to show' }).selectOption({ label: 'A total for each…' });
  await expect(dialog.getByRole('combobox', { name: 'Total of' })).toHaveValue('/points');
  await dialog.getByRole('textbox', { name: 'Name', exact: true }).fill('Points by status');
  await dialog.getByRole('button', { name: 'Save changes' }).click();
  await expect(dialog.getByRole('row', { name: /Points by status/ })).toContainText('Total points for each status › name');
  expect(datasets).toHaveLength(1);

  await dialog.getByRole('button', { name: 'Delete Points by status' }).click();
  await dialog.getByRole('button', { name: 'Keep', exact: true }).click();
  expect(datasets).toHaveLength(1);
  await dialog.getByRole('button', { name: 'Delete Points by status' }).click();
  await dialog.getByRole('button', { name: 'Delete', exact: true }).click();
  await expect(dialog.getByText('No datasets yet.')).toBeVisible();
  expect(datasets).toHaveLength(0);
});

test('without an endpoint there is nothing to read, and the tab says who can define one', async ({ page }) => {
  await stubBackend(page, []);
  await login(page);
  const dialog = await openSettings(page, 'Datasets');
  await expect(dialog.getByText(/there is none yet. Someone with the Capability Admin role can define one/)).toBeVisible();
  await expect(dialog.getByRole('button', { name: 'Read', exact: true })).toHaveCount(0);
});
