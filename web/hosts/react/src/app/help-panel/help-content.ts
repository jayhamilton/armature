import { helpPagePath, helpPanelLinks } from '@armature/core';
import { environment } from 'src/environments/environment';
import { syncController } from '../board/sync-controller';
import { renderMarkdown } from '../shared/markdown-prose/renderMarkdown';

/** Where a contributed gadget type's help lives: on the server, under `capabilities/` (INC-06d). */
const CONTRIBUTED = 'capabilities/';

/** The help pages the host carries in its own assets: gadgets' pages and the Settings tabs' pages. */
const IN_ASSETS = /^(settings\/)?[a-z0-9-]+$/;

/**
 * A help topic as HTML, for a help panel: a built in gadget's page (`table`) or a Settings tab's page
 * (`settings/endpoints`) from the host's own assets, a contributed type's page from the server, or any other page of
 * the guides from the server, such as a section the assistant cited (`tasks/share-a-board`, SPEC-INC-18, 18d). A page
 * of the guides links to the guides site, and any link opens in a new tab, never in place of the app. Rejects when
 * there is no page.
 */
export async function helpHtml(helpTopic: string): Promise<string> {
  if (helpTopic.startsWith(CONTRIBUTED)) {
    const markdown = syncController.signedIn ? await syncController.capabilities().help(helpTopic) : undefined;
    if (markdown === undefined) throw new Error('not found');
    return renderMarkdown(markdown);
  }
  if (!IN_ASSETS.test(helpTopic)) {
    const markdown = await syncController.capabilities().help(helpTopic);
    if (markdown === undefined) throw new Error('not found');
    return helpPanelLinks(renderMarkdown(withoutFrontMatter(markdown)), environment.helpUrl, helpPagePath(helpTopic));
  }
  const res = await fetch(`/assets/help/${helpTopic}.md`);
  if (!res.ok) throw new Error('not found');
  return helpPanelLinks(renderMarkdown(await res.text()), environment.helpUrl, helpPagePath(helpTopic));
}

/** A page's text without its front matter, which the server sends as written. */
function withoutFrontMatter(markdown: string): string {
  return markdown.replace(/^---\r?\n[\s\S]*?\r?\n---\r?\n/, '');
}
