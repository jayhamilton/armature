import { readFileSync } from 'node:fs';
import type { Page } from '@playwright/test';

/** The name of an AG-UI event sequence in `fixtures/agui/`. */
export type AgUiFixture =
  | 'reply-text'
  | 'reply-with-skill'
  | 'add-gadget'
  | 'board-list'
  | 'move-gadget'
  | 'remove-gadget'
  | 'remove-missing-gadget'
  | 'add-row'
  | 'row-layout-missing-row'
  | 'run-error'
  | 'compose-board'
  | 'answer-with-gadget'
  | 'update-gadget'
  | 'help-answer';

/** What a host sent to `/api/agent/chat`. */
export interface AgentChatRequest {
  message: string;
  boardContext?: { boardId?: number; boardTitle?: string; boardHref?: string };
  gadgetLibrary?: { componentType: string; title: string }[];
  boardGadgets?: { instanceId: number; title: string; componentType: string }[];
  history?: { role: string; text: string }[];
}

function fixture(name: AgUiFixture): unknown[] {
  return JSON.parse(readFileSync(new URL(`../fixtures/agui/${name}.json`, import.meta.url), 'utf8'));
}

/**
 * Answers the next chat requests with the given AG-UI fixtures, in order, as
 * the server sent events armature-ms sends (`data:{json}` frames, as Spring's
 * SseEmitter writes them). Matched on any origin: since INC-03d the React host
 * sends the chat through its own address with the session, and the Angular
 * host follows in 03e. Call after `stubBackend`, so this route wins.
 * Returns the requests the host made, for checking what it sent.
 */
export async function stubAgentChat(page: Page, ...replies: AgUiFixture[]): Promise<AgentChatRequest[]> {
  const requests: AgentChatRequest[] = [];
  await page.route('**/api/agent/chat', async (route) => {
    const request = route.request();
    requests.push(request.postDataJSON());
    const reply = replies[requests.length - 1];
    if (!reply) return route.fulfill({ status: 500 });
    await route.fulfill({
      status: 200,
      contentType: 'text/event-stream',
      body: fixture(reply)
        .map((event) => `data:${JSON.stringify(event)}\n\n`)
        .join(''),
    });
  });
  return requests;
}

/** The state of the composition `stubComposition` serves, and what the person did with it. */
export interface StubbedComposition {
  state: 'PROPOSED' | 'APPLIED' | 'REJECTED' | 'UNDONE';
  taken: string[];
}

/**
 * Serves the board composition the `compose-board` fixture points at, `/boardComposition/c-1`, on any
 * origin, as the backend does: a new board with a row and two gadgets, and links for exactly what may be
 * done in each state (apply or reject while proposed, undo once applied).
 */
export async function stubComposition(page: Page): Promise<StubbedComposition> {
  const composition: StubbedComposition = { state: 'PROPOSED', taken: [] };
  const href = '/boardComposition/c-1';
  const links = (): Record<string, unknown> => {
    const offered: Record<string, unknown> = { self: { href } };
    const link = (action: string, title: string) => (offered[`arm:${action}`] = { href: `${href}/${action}`, title });
    if (composition.state === 'PROPOSED') {
      link('apply', 'Apply this composition to the board');
      link('reject', 'Reject this composition');
    }
    if (composition.state === 'APPLIED') {
      link('undo', 'Undo this composition');
    }
    return offered;
  };
  const body = () =>
    JSON.stringify({
      id: 'c-1',
      href,
      '@type': 'BoardComposition',
      state: composition.state,
      newBoard: true,
      proposal: { title: 'Sales' },
      changes: [
        { op: 'retitleBoard', from: null, to: 'Sales' },
        { op: 'addRow', row: 'r1', to: 'two_col_equal' },
        { op: 'addGadget', gadget: 'g1', title: 'Revenue' },
        { op: 'addGadget', gadget: 'g2', title: 'Deals by stage' },
      ],
      _links: links(),
    });
  const next: Record<string, StubbedComposition['state']> = { apply: 'APPLIED', reject: 'REJECTED', undo: 'UNDONE' };
  await page.route(`**${href}**`, async (route) => {
    const request = route.request();
    const action = new URL(request.url()).pathname.split('/')[3];
    if (request.method() === 'POST' && action && next[action]) {
      composition.taken.push(action);
      composition.state = next[action]!;
    }
    await route.fulfill({ status: 200, contentType: 'application/json', body: body() });
  });
  return composition;
}
