import type { Page, Route } from '@playwright/test';

/** The stand in for `/gadgetInstance/{id}/data` and `/eventStream`: a value, and events to send. */
export class DataStub {
  value: unknown = [{ service: 'Hosting', health: 'Good' }];
  /** The data's `_links` beyond `self`, such as the commands the gadget offers now (INC-06d). */
  links: Record<string, unknown> = {};
  /** Why the data source does not answer, while it does not (INC-14a). */
  failure?: string;
  private pending: string[] = [];
  private nextId = 1;
  readonly reads: string[] = [];

  /** Tells the board that the gadget's data changed, on its next stream connection. */
  changed(gadgetId: string): void {
    this.pending.push(
      `id: ${this.nextId++}\nevent: gadget.data.changed\ndata: ${JSON.stringify({
        gadgetInstance: { id: gadgetId, href: `/gadgetInstance/${gadgetId}` },
        _links: { data: { href: `/gadgetInstance/${gadgetId}/data` } },
      })}\n\n`
    );
  }

  async serve(page: Page): Promise<void> {
    await page.context().route(/\/gadgetInstance\/[^/]+\/data$/, (route: Route) => {
      this.reads.push(route.request().url());
      if (this.failure) {
        return route.fulfill({
          status: 502,
          contentType: 'application/problem+json',
          body: JSON.stringify({
            type: 'https://jayhamilton.github.io/armature/problems/data-source-unavailable',
            title: 'The data source did not answer',
            status: 502,
            detail: this.failure,
          }),
        });
      }
      return route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          '@type': 'GadgetData',
          dataSource: { '@type': 'RestSource', updateMode: 'push' },
          value: this.value,
          _links: { self: { href: new URL(route.request().url()).pathname }, ...this.links },
        }),
      });
    });
    // Each answer ends the stream; `retry` brings the browser back at once, the way a long stream would
    // deliver the next event.
    await page.context().route(/\/eventStream\?/, (route: Route) => {
      const events = this.pending.splice(0).join('');
      return route.fulfill({ status: 200, contentType: 'text/event-stream', body: `retry: 200\n\n${events}` });
    });
  }
}
