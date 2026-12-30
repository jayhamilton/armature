import { useEffect, useRef, useState } from 'react';
import { findHeading } from '@armature/core';
import IconButton from '@mui/material/IconButton';
import { eventService } from '../eventservice/event.service';
import { useEventEffect } from 'src/lib/useEventEffect';
import { helpHtml } from './help-content';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import '../shared/markdown-prose/markdown-prose.css';
import './HelpPanel.css';

interface IHelpPanelData {
  title: string;
  helpTopic: string;
  /** A section to scroll to, by the id the guides site gives its heading (SPEC-INC-18, 18d). */
  anchor?: string;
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
  const [anchor, setAnchor] = useState('');
  const bodyRef = useRef<HTMLDivElement>(null);

  // A cited section: once its page is drawn, its heading is brought into view.
  useEffect(() => {
    if (!renderedHtml || !anchor || !bodyRef.current) return;
    findHeading(bodyRef.current, anchor)?.scrollIntoView({ block: 'start' });
  }, [renderedHtml, anchor]);

  useEventEffect(eventService.listenForOpenHelpPanelEvent(), (event) => {
    const data = event.data as IHelpPanelData;
    setAnchor(data.anchor ?? '');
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

    helpHtml(helpTopic)
      .then((html) => {
        if (thisRequestId !== requestId.current) return;
        setRenderedHtml(html);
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
            <div ref={bodyRef} className="help-body markdown-prose" dangerouslySetInnerHTML={{ __html: renderedHtml }} />
          ) : (
            <p className="help-loading">No help content is available for this gadget yet.</p>
          )}
        </div>
      )}
    </div>
  );
}
