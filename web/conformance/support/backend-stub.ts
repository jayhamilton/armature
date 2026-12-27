import type { Page, Route } from '@playwright/test';

/** The backend origin both hosts call (`environment.apihost`). */
export const API_ORIGIN = 'http://localhost:8080';

export interface StubEndpoint {
  id: string;
  name: string;
  address: string;
  description: string;
  tags: { facet: string; name: string }[];
  authType: 'none' | 'header' | 'basic';
  authHeaderName?: string;
  credentialUser?: string;
  /** It came with a capability, so nobody may change it. */
  contributed?: boolean;
}

/** A dataset as the suite needs it; the rest of its definition is kept as the host sent it. */
export type StubDataset = { id: string; name: string; endpoint: { id: string }; shape: string } & Record<string, unknown>;

/**
 * An in memory stand in for armature-ms's `/api/endpoints`, as someone who
 * may change them sees it, so the suite checks host behavior without a
 * running backend. Any other call to the backend's own address answers 404,
 * which both hosts already treat as "no backend yet". The hosts ask for the
 * endpoints at their own address, with the session (INC-14a).
 * `/approvedHost` lists `hosts`, to which approving one adds (INC-14c).
 * The same goes for `/dataset` (INC-14b), whose preview is what `preview` answers.
 */
export async function stubBackend(
  page: Page,
  seed: StubEndpoint[] = [],
  {
    canChange = true,
    test,
    datasets = [],
    preview,
    hosts = [],
  }: {
    canChange?: boolean;
    test?: (endpoint: StubEndpoint) => { status: number; body: unknown };
    datasets?: StubDataset[];
    hosts?: string[];
    preview?: (definition: Record<string, any>) => { status: number; body: unknown };
  } = {}
): Promise<StubEndpoint[]> {
  const endpoints = [...seed];
  let nextId = 1;

  const json = (route: Route, status: number, body?: unknown, headers: Record<string, string> = {}) =>
    route.fulfill({
      status,
      headers,
      contentType: status < 400 ? 'application/json' : 'application/problem+json',
      body: body === undefined ? '' : JSON.stringify(body),
    });

  await page.route(`${API_ORIGIN}/**`, (route) => json(route, 404));
  const linked = (endpoint: StubEndpoint) => ({
    ...endpoint,
    _links: canChange && !endpoint.contributed ? { 'arm:configure': {}, 'arm:remove': {} } : {},
  });

  await page.route(/\/approvedHost([/?]|$)/, async (route) => {
    const request = route.request();
    const shown = (host: string) => ({ host, configured: false, _links: { 'arm:remove': {} } });
    if (request.method() === 'GET') return json(route, 200, hosts.map(shown));
    if (request.method() === 'POST') {
      if (request.postDataJSON().host.startsWith('10.')) {
        return json(route, 400, { type: 'about:blank', title: 'Not valid', status: 400, detail: "/host: '10.0.0.9' is not public." });
      }
      hosts.push(request.postDataJSON().host);
      return json(route, 201, shown(hosts.at(-1)!));
    }
    hosts.splice(hosts.indexOf(decodeURIComponent(new URL(request.url()).pathname.split('/').pop()!)), 1);
    return route.fulfill({ status: 204 });
  });

  await page.route(/\/api\/endpoints([/?]|$)/, async (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    const method = request.method();

    if (path === '/api/endpoints') {
      if (method === 'GET') return json(route, 200, endpoints.map(linked), canChange ? { Link: '</api/endpoints>; rel="arm:create"' } : {});
      if (method === 'POST') {
        const { credentialValue: _secret, ...created } = request.postDataJSON();
        const endpoint = { ...created, id: `ep-${nextId++}` } as StubEndpoint;
        endpoints.push(endpoint);
        return json(route, 201, linked(endpoint));
      }
    }

    if (path === '/api/endpoints/test' && test) {
      const { status, body } = test(request.postDataJSON());
      return json(route, status, body);
    }

    const match = path.match(/^\/api\/endpoints\/([^/]+)$/);
    if (match) {
      const index = endpoints.findIndex((e) => e.id === match[1]);
      if (index === -1) return json(route, 404);
      if (method === 'PUT') {
        const { credentialValue: _secret, ...updated } = request.postDataJSON();
        endpoints[index] = { ...updated, id: match[1] };
        return json(route, 200, linked(endpoints[index]!));
      }
      if (method === 'DELETE') {
        endpoints.splice(index, 1);
        return route.fulfill({ status: 204 });
      }
    }

    return json(route, 404);
  });

  await page.route(/\/dataset([/?]|$)/, async (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    const method = request.method();
    const shown = (dataset: StubDataset) => ({
      ...dataset,
      _links: { self: { href: `/dataset/${dataset.id}` }, 'arm:configure': {}, 'arm:remove': {} },
    });

    if (path === '/dataset' && method === 'GET') {
      return json(route, 200, datasets.map(shown), { Link: '</dataset>; rel="arm:create"' });
    }
    if (path === '/dataset' && method === 'POST') {
      const dataset = { ...request.postDataJSON(), id: `ds-${nextId++}` } as StubDataset;
      datasets.push(dataset);
      return json(route, 201, shown(dataset));
    }
    if (path === '/dataset/preview' && preview) {
      const { status, body } = preview(request.postDataJSON());
      return json(route, status, body);
    }
    const index = datasets.findIndex(({ id }) => path === `/dataset/${id}`);
    if (index >= 0 && method === 'PATCH') {
      datasets[index] = { ...datasets[index]!, ...request.postDataJSON() };
      return json(route, 200, shown(datasets[index]!));
    }
    if (index >= 0 && method === 'DELETE') {
      datasets.splice(index, 1);
      return route.fulfill({ status: 204 });
    }
    return json(route, 404);
  });

  return endpoints;
}
