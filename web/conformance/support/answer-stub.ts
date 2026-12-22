import { readFileSync } from 'node:fs';
import type { Page, Route } from '@playwright/test';
import type { FakeBoardServer } from './board-server-stub';

/** What happened to the answer `stubAnswer` serves. */
export interface StubbedAnswer {
  /** The board each pin named, or `null` for a pin with no board. */
  pins: (string | null)[];
  /** The pinned gadget's id on the fake server, once pinned. */
  gadgetId?: string;
}

/** A library entry, as the backend stores it under a gadget's `properties.gadget`. */
function libraryEntry(componentType: string, title: string): Record<string, unknown> {
  const library = JSON.parse(
    readFileSync(new URL('../../hosts/react/public/assets/api/library.json', import.meta.url), 'utf8')
  ) as { componentType: string }[];
  const entry = library.find((candidate) => candidate.componentType === componentType)!;
  return { ...entry, title };
}

/**
 * Serves the answer the `answer-with-gadget` fixture points at, `/answer/a-1`, and pinning it, on any origin,
 * as the backend does (SPEC-INC-05, 05a and 05b): a table of devices read from Device Management, `arm:pin`
 * until it is pinned and `arm:pinnedAnswer` after. Pinning adds the answer's gadget to `server`'s board in
 * a new row, so the host finds it there when it syncs.
 */
export async function stubAnswer(page: Page, server: FakeBoardServer, value: unknown): Promise<StubbedAnswer> {
  const stubbed: StubbedAnswer = { pins: [] };
  const answerHref = '/answer/a-1';
  const pinnedHref = '/pinnedAnswer/p-1';
  const properties = {
    gadget: libraryEntry('TableComponent', 'Devices'),
    dataSource: { '@type': 'RestSource', endpoint: { id: 'demo-devices' }, path: '/resource', updateMode: 'push' },
  };
  let boardId: string | undefined;

  const answer = () => ({
    id: 'a-1',
    href: answerHref,
    '@type': 'Answer',
    question: 'How are my devices?',
    gadget: { type: 'TableComponent', title: 'Devices', properties },
    value,
    answeredAt: '2026-12-22T01:00:00Z',
    _links: stubbed.gadgetId
      ? { self: { href: answerHref }, 'arm:pinnedAnswer': { href: pinnedHref } }
      : { self: { href: answerHref }, 'arm:pin': { href: `${answerHref}/pin`, title: 'Pin this answer to a board' } },
  });
  const pinned = () => ({
    id: 'p-1',
    href: pinnedHref,
    '@type': 'PinnedAnswer',
    question: 'How are my devices?',
    state: 'FRESH',
    value,
    refreshedAt: '2026-12-22T01:00:00Z',
    answer: { id: 'a-1', href: answerHref },
    board: { id: boardId, href: `/board/${boardId}` },
    gadgetInstance: { id: stubbed.gadgetId, href: `/gadgetInstance/${stubbed.gadgetId}` },
    _links: { self: { href: pinnedHref }, 'arm:refresh': { href: `${pinnedHref}/refresh` } },
  });
  const json = (route: Route, status: number, body: unknown) =>
    route.fulfill({ status, contentType: 'application/json', body: JSON.stringify(body) });

  await page.context().route(/\/answer\/a-1(\/pin)?$/, async (route) => {
    const request = route.request();
    if (request.method() === 'POST') {
      const asked = (request.postDataJSON() as { board?: { id?: string } } | null)?.board?.id ?? null;
      stubbed.pins.push(asked);
      boardId = asked ?? [...server.boards.keys()][0];
      stubbed.gadgetId = server.addGadgetElsewhere(boardId!, 'TableComponent', 'Devices', properties as never);
      return json(route, 201, pinned());
    }
    return json(route, 200, answer());
  });
  await page.context().route(/\/pinnedAnswer\/p-1$/, (route) => json(route, 200, pinned()));
  return stubbed;
}
