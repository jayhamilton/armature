import { useMemo, type MouseEvent } from 'react';
import { assistantReplyLinks, helpPanelTarget, type HelpSources } from '@armature/core';
import { environment } from 'src/environments/environment';
import { renderMarkdown } from '../shared/markdown-prose/renderMarkdown';
import { openHelpSection } from './help-links';
import '../shared/markdown-prose/markdown-prose.css';

/**
 * An assistant reply, drawn as markdown (SPEC-INC-18, 18d): links, bold, and numbered steps show. A link to a section
 * of the user guide opens it in the help panel; a link to a section the guides do not have shows as its words.
 */
export function AssistantReply({ content, sources }: { content: string; sources?: HelpSources }) {
  const html = useMemo(
    () => assistantReplyLinks(renderMarkdown(content), sources, environment.helpUrl),
    [content, sources],
  );

  function onClick(event: MouseEvent<HTMLDivElement>) {
    const link = (event.target as HTMLElement).closest('a');
    const target = helpPanelTarget(link?.getAttribute('href'));
    if (!link || !target) return;
    event.preventDefault();
    openHelpSection(link.textContent ?? '', target.topic, target.anchor);
  }

  return (
    <div
      className="agent-panel-reply markdown-prose"
      onClick={onClick}
      dangerouslySetInnerHTML={{ __html: html }}
    />
  );
}
