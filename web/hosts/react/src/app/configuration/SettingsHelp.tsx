import { useEffect, useState } from 'react';
import IconButton from '@mui/material/IconButton';
import type { HelpTopic } from '@armature/core';
import { helpHtml } from '../help-panel/help-content';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import '../shared/markdown-prose/markdown-prose.css';
import '../help-panel/HelpPanel.css';

/**
 * The help side panel of the Settings dialog: the page on the open tab, beside the tab.
 *
 * The app's own help panel sits behind the dialog's backdrop, and a modal dialog hides the rest of the page from
 * assistive technology, so the dialog shows the help itself, in the same panel style. It follows the tab: open it on
 * Endpoints, select Datasets, and it shows the Datasets page.
 */
export function SettingsHelp({ id, topic, onClose }: { id: string; topic: HelpTopic; onClose: () => void }) {
  // The page loaded last, with the topic it is for: a page for another tab is not shown while this tab's loads.
  const [page, setPage] = useState<{ helpTopic: string; html?: string }>({ helpTopic: '' });
  const loaded = page.helpTopic === topic.helpTopic ? page : undefined;
  const html = loaded?.html;
  const failed = loaded !== undefined && html === undefined;

  useEffect(() => {
    let current = true;
    helpHtml(topic.helpTopic)
      .then((html) => current && setPage({ helpTopic: topic.helpTopic, html }))
      .catch(() => current && setPage({ helpTopic: topic.helpTopic }));
    // A slow page for the tab before must not replace this one's.
    return () => {
      current = false;
    };
  }, [topic.helpTopic]);

  return (
    <aside className="help-panel settings-help" id={id} aria-label={`Help: ${topic.title}`}>
      <div className="help-panel-header">
        <span className="help-panel-title">Help: {topic.title}</span>
        <IconButton className="help-panel-close" onClick={onClose} size="small" aria-label="Close help">
          <MatIcon>close</MatIcon>
        </IconButton>
      </div>
      <div className="help-panel-body">
        {html !== undefined ? (
          <div className="help-body markdown-prose" dangerouslySetInnerHTML={{ __html: html }} />
        ) : (
          <p className="help-loading">{failed ? 'No help content is available for this tab yet.' : 'Loading…'}</p>
        )}
      </div>
    </aside>
  );
}
