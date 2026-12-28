import { useEffect, useRef, useState } from 'react';
import { appConfigService } from '../app-config/app-config.service';
import { boardService } from '../board/board.service';
import { eventService } from '../eventservice/event.service';
import { useEventEffect } from 'src/lib/useEventEffect';
import { useObservableValue } from 'src/lib/useObservable';
import { AgentPanel } from '../agent/AgentPanel';
import { Board } from '../board/Board';
import { ConfigPanel } from '../config-panel/ConfigPanel';
import { HelpPanel } from '../help-panel/HelpPanel';
import { Layout } from '../layout/Layout';
import { Library } from '../library/Library';
import { Hiearchy } from '../board/board.model';
import './Sidenav.css';

type PanelName = 'layout' | 'config' | 'library' | 'help' | 'agent' | null;

/**
 * Ported from armature-ui's SidenavComponent. The Angular original needed
 * five nested mat-drawer-containers because Material doesn't allow two
 * mat-drawers at the same position in one container — every panel here
 * (layout/config/library/help/agent) instead reads from one `openPanel`
 * state value, which gives "opening one closes the others" for free
 * instead of the original's explicit close-the-other-four calls at every
 * open site.
 */
export function Sidenav() {
  const [openPanel, setOpenPanel] = useState<PanelName>(null);
  const libraryCollapsed = useObservableValue(
    appConfigService.libraryPanelCollapsed$,
    () => appConfigService.libraryPanelCollapsed
  );

  const openConfigInstanceId = useRef(-1);
  const previousOpenPanel = useRef<PanelName>(null);

  // With no board left there is nothing for a panel to act on.
  function closeWithoutBoards() {
    boardService.getBoardCollection().subscribe(({ boardList }) => {
      if (!boardList.some((board) => board.relationship === Hiearchy.PARENT)) setOpenPanel(null);
    });
  }

  // The single reliable "the config panel actually finished closing" signal
  // — fires whether it closed via its own close button, opening a different
  // panel, or the board list becoming empty.
  useEffect(() => {
    if (previousOpenPanel.current === 'config' && openPanel !== 'config') {
      eventService.emitConfigPanelClosedEvent({ data: { instanceId: openConfigInstanceId.current } });
    }
    previousOpenPanel.current = openPanel;
  }, [openPanel]);

  function togglePanel(panel: Exclude<PanelName, null>) {
    setOpenPanel((current) => (current === panel ? null : panel));
  }

  useEventEffect(eventService.listenForBoardSideLayoutEvent(), () => togglePanel('layout'));

  useEventEffect(eventService.listenForOpenConfigPanelEvent(), (event) => {
    openConfigInstanceId.current = event.data.instanceId;
    setOpenPanel('config');
  });
  useEventEffect(eventService.listenForCloseConfigPanelEvent(), () => {
    setOpenPanel((current) => (current === 'config' ? null : current));
  });

  useEventEffect(eventService.listenForLibraryOpenMenuEvent(), () => togglePanel('library'));
  useEventEffect(eventService.listenForCloseLibraryPanelEvent(), () => {
    setOpenPanel((current) => (current === 'library' ? null : current));
  });

  useEventEffect(eventService.listenForOpenHelpPanelEvent(), () => setOpenPanel('help'));
  useEventEffect(eventService.listenForCloseHelpPanelEvent(), () => {
    setOpenPanel((current) => (current === 'help' ? null : current));
  });

  useEventEffect(eventService.listenForOpenAgentPanelEvent(), () => setOpenPanel('agent'));
  useEventEffect(eventService.listenForCloseAgentPanelEvent(), () => {
    setOpenPanel((current) => (current === 'agent' ? null : current));
  });

  useEventEffect(eventService.listenForBoardDeletedCompleteEvent(), closeWithoutBoards);
  useEventEffect(eventService.listenForBoardsChangedElsewhereEvent(), closeWithoutBoards);

  return (
    <div className="sidenav-root">
      <div className="example-sidenav-content">
        <Board />
      </div>

      {/*
        Every panel below is a mat-drawer position="end" in the Angular
        original: panels dock to the right edge of the screen, not the left. DOM order here (after .example-sidenav-content,
        not before) is what makes that true in a plain flex row: the open
        panel is the flex item closest to the right edge, same as the
        nesting order layout > config > library > help > agent put agent
        closest to the true right edge in the original.
      */}
      <div className={['side-panel-slot', openPanel === 'layout' ? 'open' : ''].filter(Boolean).join(' ')}>
        <Layout />
      </div>

      <div className={['side-panel-slot', openPanel === 'config' ? 'open' : ''].filter(Boolean).join(' ')}>
        <ConfigPanel />
      </div>

      <div
        className={[
          'side-panel-slot',
          openPanel === 'library' ? 'open' : '',
          libraryCollapsed ? 'library-collapsed' : '',
        ]
          .filter(Boolean)
          .join(' ')}
      >
        <Library open={openPanel === 'library'} />
      </div>

      <div className={['side-panel-slot', openPanel === 'help' ? 'open' : ''].filter(Boolean).join(' ')}>
        <HelpPanel />
      </div>

      <div className={['side-panel-slot', openPanel === 'agent' ? 'open' : ''].filter(Boolean).join(' ')}>
        <AgentPanel />
      </div>
    </div>
  );
}
