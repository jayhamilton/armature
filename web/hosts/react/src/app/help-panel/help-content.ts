import { helpPagePath, helpPanelLinks } from '@armature/core';
import { environment } from 'src/environments/environment';
import { syncController } from '../board/sync-controller';
import { renderMarkdown } from '../shared/markdown-prose/renderMarkdown';

/** Where a contributed gadget type's help lives: on the server, under `capabilities/` (INC-06d). */
const CONTRIBUTED = 'capabilities/';

/**
 * A help topic as HTML, for a help panel: a built in gadget's page (`table`) or a Settings tab's page
 * (`settings/endpoints`) from the host's own assets, or a contributed type's page from the server. A built in page
 * links to the guides site, and any link opens in a new tab, never in place of the app. Rejects when there is no page.
 */
export async function helpHtml(helpTopic: string): Promise<string> {
  if (helpTopic.startsWith(CONTRIBUTED)) {
    const markdown = syncController.signedIn ? await syncController.capabilities().help(helpTopic) : undefined;
    if (markdown === undefined) throw new Error('not found');
    return renderMarkdown(markdown);
  }
  const res = await fetch(`/assets/help/${helpTopic}.md`);
  if (!res.ok) throw new Error('not found');
  return helpPanelLinks(renderMarkdown(await res.text()), environment.helpUrl, helpPagePath(helpTopic));
}
