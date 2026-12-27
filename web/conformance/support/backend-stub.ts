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
}

/**
 * An in memory stand in for armature-ms's `/api/endpoints`, as someone who
 * may change them sees it, so the suite checks host behavior without a
 * running backend. Any other call to the backend's own address answers 404,
 * which both hosts already treat as "no backend yet". The hosts ask for the
 * endpoints at their own address, with the session (INC-14a).
 */
export async function stubBackend(
  page: Page,
  seed: StubEndpoint[] = [],
  { canChange = true, test }: { canChange?: boolean; test?: (endpoint: StubEndpoint) => { status: number; body: unknown } } = {}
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
  await page.route(/\/api\/endpoints([/?]|$)/, async (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    const method = request.method();

    if (path === '/api/endpoints') {
      if (method === 'GET') return json(route, 200, endpoints, canChange ? { Link: '</api/endpoints>; rel="arm:create"' } : {});
      if (method === 'POST') {
        const { credentialValue: _secret, ...created } = request.postDataJSON();
        const endpoint = { ...created, id: `ep-${nextId++}` } as StubEndpoint;
        endpoints.push(endpoint);
        return json(route, 201, endpoint);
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
        return json(route, 200, endpoints[index]);
      }
      if (method === 'DELETE') {
        endpoints.splice(index, 1);
        return route.fulfill({ status: 204 });
      }
    }

    return json(route, 404);
  });

  return endpoints;
}
