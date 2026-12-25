import type { Page, Route } from '@playwright/test';

/** What a contributed gadget type's help page says, as the fiber capability's page would. */
export const CONNECTION_HEALTH_HELP = '# Connection health\n\nShows whether the main office fiber line is up or down.\n';

/**
 * The stand in for what a capability contributes on the server (INC-06d): `/gadgetType` lists the fiber
 * capability's Connection health type while `live` is true, its help page is served under
 * `/help/capabilities/`, and its repair ticket command answers with the ticket it made. The backend's
 * side is tested in CapabilityContributionsApiTest and RepairTicketTest.
 */
export class CapabilityStub {
  live = true;
  readonly commandsRun: string[] = [];

  /** The command link a gadget's data carries while the connection is down. */
  static openTicket(gadgetId: string) {
    return { href: `/gadgetInstance/${gadgetId}/command/fiber.openTicket`, name: 'fiber.openTicket', title: 'Open a repair ticket' };
  }

  async serve(page: Page): Promise<void> {
    await page.context().route(/\/gadgetType(\?.*)?$/, (route: Route) =>
      route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(this.live ? [PIE, CONNECTION_HEALTH] : [PIE]) })
    );
    await page.context().route(/\/help\/capabilities\/[^/]+$/, (route: Route) =>
      this.live && route.request().url().endsWith('/fiber-connection-health')
        ? route.fulfill({ status: 200, contentType: 'text/markdown', body: CONNECTION_HEALTH_HELP })
        : route.fulfill({ status: 404, contentType: 'application/problem+json', body: JSON.stringify({ type: 'resource-not-found', title: 'Not found', status: 404 }) })
    );
    await page.context().route(/\/gadgetInstance\/[^/]+\/command\/[^/]+$/, (route: Route) => {
      this.commandsRun.push(new URL(route.request().url()).pathname);
      return route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ '@type': 'CommandResult', command: 'fiber.openTicket', title: 'Open a repair ticket', status: 201, resource: { id: 'TT-1' } }),
      });
    });
  }
}

const PIE = { id: 'PieChartComponent', href: '/gadgetType/PieChartComponent', '@type': 'GadgetType', componentType: 'PieChartComponent', title: 'Pie Chart' };

const CONNECTION_HEALTH = {
  id: 'ConnectionHealthGadget',
  href: '/gadgetType/ConnectionHealthGadget',
  '@type': 'GadgetType',
  componentType: 'StatisticComponent',
  type: 'ConnectionHealthGadget',
  capability: 'fiber',
  title: 'Connection health',
  subtitle: 'Fiber line status',
  description: 'Shows whether the main office fiber connection is good or down, from the fiber service.',
  icon: 'router',
  tags: [],
  actions: [{ name: 'add' }],
  propertyPages: [],
  helpTopic: 'capabilities/fiber-connection-health',
  dataSource: { '@type': 'RestSource', endpoint: { id: 'demo-fiber' }, path: '/service', updateMode: 'push', capability: 'fiber' },
};
