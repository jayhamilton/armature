import { useEffect, useRef, useState } from 'react';
import Card from '@mui/material/Card';
import CardHeader from '@mui/material/CardHeader';
import IconButton from '@mui/material/IconButton';
import Tooltip from '@mui/material/Tooltip';
import { appConfigService } from '../app-config/app-config.service';
import { eventService } from '../eventservice/event.service';
import { useObservableValue } from 'src/lib/useObservable';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import { libraryKeyOf, libraryService } from './library.service';
import { syncController, type SyncView } from '../board/sync-controller';
import type { IGadget } from '../gadgets/common/gadget-common/gadget-base/gadget.model';
import './Library.css';

/**
 * Ported from armature-ui's LibraryComponent. CdkVirtualScrollViewport's
 * measure-inside-an-animating-drawer workaround doesn't carry over — the
 * library here is a plain scrolling list rather than a virtualized one
 * (library.json holds ~11 gadgets, well within "just render them all").
 */

/** Look prototype: "Bar Chart" as "Bar chart". */
function sentenceCase(title: string): string {
  return title.replace(/ ([A-Z])([a-z])/g, (_, first: string, next: string) => ` ${first.toLowerCase()}${next}`);
}

/** Look prototype: what each built in gadget is for, in a reader's words. */
const PLAIN_PURPOSE: Readonly<Record<string, string>> = {
  BarChartComponent: 'Compare amounts side by side',
  AreaChartComponent: 'See totals rise and fall over time',
  PieChartComponent: 'Show how a whole splits into parts',
  BubbleChartComponent: 'Compare things on three measures at once',
  NumberCardComponent: 'A few headline numbers together',
  LineChartComponent: 'Follow a trend over time',
  TableComponent: 'Rows and columns, like a spreadsheet',
  StatisticComponent: 'One number that matters, with its change',
  TextComponent: 'Notes, headings, and lists',
  VideoComponent: 'Play a YouTube video',
  IllustrationComponent: 'A picture to set the tone',
};

export function Library({ open = false }: { open?: boolean }) {
  const [builtIn, setBuiltIn] = useState<IGadget[]>([]);
  const [contributed, setContributed] = useState<IGadget[]>([]);
  const view = useObservableValue(syncController.view$, (): SyncView => ({ kind: 'standalone' }));
  const library = [...builtIn, ...contributed].sort((a, b) => a.title.localeCompare(b.title));
  const collapsed = useObservableValue(
    appConfigService.libraryPanelCollapsed$,
    () => appConfigService.libraryPanelCollapsed
  );
  const lastAddTime = useRef(0);

  useEffect(() => {
    libraryService.getLibrary().subscribe((libraryData) => {
      setBuiltIn(libraryData);
    });
  }, []);

  // What capabilities contribute comes and goes on the server, so it is read again each time the panel
  // opens and when the person signs in or out (INC-06d).
  useEffect(() => {
    let live = true;
    void libraryService.contributedTypes().then((types) => live && setContributed(types));
    return () => {
      live = false;
    };
  }, [open, view.kind]);

  function addGadget(gadgetData: IGadget) {
    const now = Date.now();
    if (now - lastAddTime.current < 1000) return;
    lastAddTime.current = now;
    eventService.emitLibraryAddGadgetEvent({ data: gadgetData });
  }

  function close() {
    eventService.emitCloseLibraryPanelEvent();
  }

  function toggleCollapsed() {
    appConfigService.toggleLibraryPanelCollapsed();
  }

  return (
    <div className="library-panel">
      <div className={['library-panel-header', collapsed ? 'collapsed' : ''].filter(Boolean).join(' ')}>
        {!collapsed && <span className="library-panel-title">Add to this board</span>}
        <div className="library-panel-header-actions">
          <Tooltip title={collapsed ? 'Expand' : 'Collapse'} placement="left">
            <IconButton
              className="library-panel-header-btn"
              onClick={toggleCollapsed}
              size="small"
              aria-label={collapsed ? 'Expand gadget library panel' : 'Collapse gadget library panel'}
            >
              <MatIcon>{collapsed ? 'chevron_left' : 'chevron_right'}</MatIcon>
            </IconButton>
          </Tooltip>
          <IconButton
            className="library-panel-header-btn library-panel-close"
            onClick={close}
            size="small"
            aria-label="Close gadget library panel"
          >
            <MatIcon>close</MatIcon>
          </IconButton>
        </div>
      </div>

      <div className="library-panel-body">
        {collapsed ? (
          <div className="library-icon-rail">
            {library.map((gadget) => (
              <Tooltip key={libraryKeyOf(gadget)} title={gadget.title} placement="left">
                <IconButton
                  className="library-icon-button"
                  onClick={() => addGadget(gadget)}
                  aria-label={`Add ${gadget.title}`}
                >
                  <MatIcon className="library-rail-icon">{gadget.icon}</MatIcon>
                </IconButton>
              </Tooltip>
            ))}
          </div>
        ) : (
          <div className="library-viewport">
            {library.map((gadget) => (
              <Card
                key={libraryKeyOf(gadget)}
                className="library-card"
                data-capability={gadget.capability}
              >
                <Tooltip title={`Add ${gadget.title}`}>
                  <IconButton
                    className="library-card-add-btn"
                    onClick={() => addGadget(gadget)}
                    aria-label={`Add ${gadget.title}`}
                    size="small"
                  >
                    <MatIcon>{gadget.actions?.[0]?.name ?? 'add'}</MatIcon>
                  </IconButton>
                </Tooltip>
                {/* Look prototype: a plain name and one line on what it is for; no type jargon or tag chips. */}
                <CardHeader
                  avatar={<MatIcon className="library-icon">{gadget.icon}</MatIcon>}
                  title={sentenceCase(gadget.title)}
                  subheader={PLAIN_PURPOSE[gadget.componentType] ?? gadget.description}
                />
              </Card>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
