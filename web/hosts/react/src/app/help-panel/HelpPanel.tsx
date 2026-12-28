import { useRef, useState } from 'react';
import IconButton from '@mui/material/IconButton';
import { helpPanelLinks } from '@armature/core';
import { environment } from 'src/environments/environment';
import { eventService } from '../eventservice/event.service';
import { syncController } from '../board/sync-controller';
import { useEventEffect } from 'src/lib/useEventEffect';
import { renderMarkdown } from '../shared/markdown-prose/renderMarkdown';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import '../shared/markdown-prose/markdown-prose.css';
import './HelpPanel.css';

interface IHelpPanelData {
  title: string;
  helpTopic: string;
}

/** Where a contributed gadget type's help lives: on the server, under `capabilities/` (INC-06d). */
const CONTRIBUTED = 'capabilities/';

/** A built in gadget's page from the host's own assets, or a contributed type's page from the server. */
async function markdownOf(helpTopic: string): Promise<string> {
  if (helpTopic.startsWith(CONTRIBUTED)) {
    const markdown = syncController.signedIn ? await syncController.capabilities().help(helpTopic) : undefined;
    if (markdown === undefined) throw new Error('not found');
    return markdown;
  }
  const res = await fetch(`/assets/help/${helpTopic}.md`);
  if (!res.ok) throw new Error('not found');
  return res.text();
}

/** Ported from armature-ui's HelpPanelComponent. */
export function HelpPanel() {
  const [gadgetTitle, setGadgetTitle] = useState('');
  const [hasData, setHasData] = useState(false);
  const [loading, setLoading] = useState(false);
  const [renderedHtml, setRenderedHtml] = useState('');
  // Guards against a slow-loading fetch for a previous gadget's help topic
  // resolving after the user has already switched to another gadget.
  const requestId = useRef(0);

  useEventEffect(eventService.listenForOpenHelpPanelEvent(), (event) => {
    const data = event.data as IHelpPanelData;
    loadHelp(data.title, data.helpTopic);
  });

  useEventEffect(eventService.listenForCloseHelpPanelEvent(), () => {
    requestId.current++;
    setGadgetTitle('');
    setHasData(false);
    setLoading(false);
    setRenderedHtml('');
  });

  function loadHelp(title: string, helpTopic: string) {
    const thisRequestId = ++requestId.current;
    setGadgetTitle(title);
    setHasData(true);
    setLoading(true);
    setRenderedHtml('');

    markdownOf(helpTopic)
      .then((markdown) => {
        if (thisRequestId !== requestId.current) return;
        const html = renderMarkdown(markdown);
        // A built in page links to the guides site; any link opens in a new tab, never in place of the app.
        setRenderedHtml(helpTopic.startsWith(CONTRIBUTED) ? html : helpPanelLinks(html, environment.helpUrl));
        setLoading(false);
      })
      .catch(() => {
        if (thisRequestId !== requestId.current) return;
        setRenderedHtml('');
        setLoading(false);
      });
  }

  function close() {
    eventService.emitCloseHelpPanelEvent();
  }

  return (
    <div className="help-panel">
      <div className="help-panel-header">
        <span className="help-panel-title">Help: {gadgetTitle}</span>
        <IconButton className="help-panel-close" onClick={close} size="small" aria-label="Close help panel">
          <MatIcon>close</MatIcon>
        </IconButton>
      </div>

      {hasData && (
        <div className="help-panel-body">
          {loading ? (
            <p className="help-loading">Loading…</p>
          ) : renderedHtml ? (
            <div className="help-body markdown-prose" dangerouslySetInnerHTML={{ __html: renderedHtml }} />
          ) : (
            <p className="help-loading">No help content is available for this gadget yet.</p>
          )}
        </div>
      )}
    </div>
  );
}
