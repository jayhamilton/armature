import { Injectable, Injector, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { from, map, Observable } from 'rxjs';
import { marked } from 'marked';
import { helpPagePath, helpPanelLinks } from '@armature/core';
import { environment } from 'src/environments/environment';
import { SyncController } from '../board/sync-controller.service';

/** Where a contributed gadget type's help lives: on the server, under `capabilities/` (INC-06d). */
const CONTRIBUTED = 'capabilities/';

/**
 * Help topics as HTML, for the help panels: a built in gadget's page (`table`) or a Settings tab's page
 * (`settings/endpoints`) from the host's own assets, or a contributed type's page from the server. A built in page
 * links to the guides site, and any link opens in a new tab, never in place of the app. Errors when there is no page.
 */
@Injectable({ providedIn: 'root' })
export class HelpContentService {
  private readonly http = inject(HttpClient);
  // Asked for only when a contributed page is wanted, so showing a built in page needs no sync engine.
  private readonly injector = inject(Injector);

  html(helpTopic: string): Observable<string> {
    if (helpTopic.startsWith(CONTRIBUTED)) {
      return from(
        (async () => {
          const sync = this.injector.get(SyncController).sync;
          const markdown = sync.signedIn ? await sync.capabilities().help(helpTopic) : undefined;
          if (markdown === undefined) throw new Error('not found');
          return marked.parse(markdown, { async: false }) as string;
        })()
      );
    }
    return this.http
      .get(`assets/help/${helpTopic}.md`, { responseType: 'text' })
      .pipe(map((markdown) => helpPanelLinks(marked.parse(markdown, { async: false }) as string, environment.helpUrl, helpPagePath(helpTopic))));
  }
}
