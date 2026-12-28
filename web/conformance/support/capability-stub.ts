import type { Page, Route } from '@playwright/test';

/** What a contributed gadget type's help page says, as the hosting capability's page would. */
export const SITE_HEALTH_HELP = '# Site health\n\nShows whether the online store is fast or slow.\n';

/**
 * The stand in for what a capability contributes on the server (INC-06d): `/gadgetType` lists the hosting
 * capability's Site health type while `live` is true, its help page is served under
 * `/help/capabilities/`, and its support ticket command answers with the ticket it made. The backend's
 * side is tested in CapabilityContributionsApiTest and SupportTicketTest.
 */
export class CapabilityStub {
  live = true;
  readonly commandsRun: string[] = [];
  /** The manifests registered through the Capabilities tab (INC-06e). */
  readonly registered: unknown[] = [];

  /** Whether the list offers arm:register, as the backend does only for capability:manage (INC-10c). */
  canRegister = true;

  /** The command link a gadget's data carries while the site is slow. */
  static openTicket(gadgetId: string) {
    return { href: `/gadgetInstance/${gadgetId}/command/hosting.openTicket`, name: 'hosting.openTicket', title: 'Open a support ticket' };
  }

  async serve(page: Page): Promise<void> {
    await page.context().route(/\/gadgetType(\?.*)?$/, (route: Route) =>
      route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(this.live ? [PIE, SITE_HEALTH] : [PIE]) })
    );
    await page.context().route(/\/help\/capabilities\/[^/]+$/, (route: Route) =>
      this.live && route.request().url().endsWith('/hosting-site-health')
        ? route.fulfill({ status: 200, contentType: 'text/markdown', body: SITE_HEALTH_HELP })
        : route.fulfill({ status: 404, contentType: 'application/problem+json', body: JSON.stringify({ type: 'resource-not-found', title: 'Not found', status: 404 }) })
    );
    // The Capabilities tab: the list, Hosting's lifecycle links, and registering a manifest.
    await page.context().route(/\/capability(\/[^?]*)?(\?.*)?$/, (route: Route) => {
      const request = route.request();
      const path = new URL(request.url()).pathname;
      if (request.method() === 'GET' && path === '/capability') {
        return route.fulfill({
          status: 200,
          contentType: 'application/json',
          headers: this.canRegister ? { Link: '</capability>; rel="arm:register"; title="Register a capability"' } : {},
          body: JSON.stringify([hosting(this.live)]),
        });
      }
      if (request.method() === 'POST' && path === '/capability/hosting/disable') {
        this.live = false;
        return route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(hosting(false)) });
      }
      if (request.method() === 'POST' && path === '/capability/hosting/enable') {
        this.live = true;
        return route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(hosting(true)) });
      }
      if (request.method() === 'POST' && path === '/capability') {
        const manifest = request.postDataJSON() as { id?: string; displayName?: string };
        if (!manifest.displayName) {
          return route.fulfill({
            status: 422,
            contentType: 'application/problem+json',
            body: JSON.stringify({
              type: 'https://jayhamilton.github.io/armature/problems/capability-manifest-invalid',
              title: 'Capability manifest invalid',
              status: 422,
              errors: [{ pointer: '/displayName', detail: 'is required.' }],
            }),
          });
        }
        this.registered.push(manifest);
        return route.fulfill({
          status: 201,
          contentType: 'application/json',
          body: JSON.stringify({
            id: manifest.id,
            href: `/capability/${manifest.id}`,
            '@type': 'Capability',
            publisher: 'conformance',
            version: '1.0.0',
            displayName: manifest.displayName,
            state: 'INACTIVE',
            contributes: { help: 1 },
            _links: { 'arm:activate': { href: `/capability/${manifest.id}/activate`, title: 'Activate this capability now' } },
          }),
        });
      }
      return route.fulfill({ status: 404, contentType: 'application/problem+json', body: JSON.stringify({ type: 'resource-not-found', title: 'Not found', status: 404 }) });
    });
    await page.context().route(/\/gadgetInstance\/[^/]+\/command\/[^/]+$/, (route: Route) => {
      this.commandsRun.push(new URL(route.request().url()).pathname);
      return route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ '@type': 'CommandResult', command: 'hosting.openTicket', title: 'Open a support ticket', status: 201, resource: { id: 'TT-1' } }),
      });
    });
  }
}

/** Hosting as `/capability` lists it: active with a Disable link, or disabled with an Enable link. */
function hosting(live: boolean) {
  return {
    id: 'hosting',
    href: '/capability/hosting',
    '@type': 'Capability',
    publisher: 'armature-demo',
    version: '1.1.0',
    displayName: 'Hosting',
    state: live ? 'ACTIVE' : 'DISABLED',
    contributes: { endpoints: 1, dataSources: 1, gadgets: 1, commands: 1, menus: 1, configuration: 1, help: 1 },
    _links: live
      ? { 'arm:disable': { href: '/capability/hosting/disable', title: 'Turn this capability off' }, 'arm:configuration': { href: '/capability/hosting/configuration' } }
      : { 'arm:enable': { href: '/capability/hosting/enable', title: 'Turn this capability on again' }, 'arm:configuration': { href: '/capability/hosting/configuration' } },
  };
}

const PIE = { id: 'PieChartComponent', href: '/gadgetType/PieChartComponent', '@type': 'GadgetType', componentType: 'PieChartComponent', title: 'Pie Chart' };

const SITE_HEALTH = {
  id: 'SiteHealthGadget',
  href: '/gadgetType/SiteHealthGadget',
  '@type': 'GadgetType',
  componentType: 'StatisticComponent',
  type: 'SiteHealthGadget',
  capability: 'hosting',
  title: 'Site health',
  subtitle: 'Is the site fast?',
  description: 'Shows whether the online store is fast or slow, from the hosting service.',
  icon: 'speed',
  tags: [],
  actions: [{ name: 'add' }],
  propertyPages: [],
  helpTopic: 'capabilities/hosting-site-health',
  dataSource: { '@type': 'RestSource', endpoint: { id: 'demo-hosting' }, path: '/site', updateMode: 'push', capability: 'hosting' },
};
