import { useEffect, useState } from 'react';
import AppBar from '@mui/material/AppBar';
import IconButton from '@mui/material/IconButton';
import Toolbar from '@mui/material/Toolbar';
import Tooltip from '@mui/material/Tooltip';
import { useNavigate } from 'react-router-dom';
import { environment } from 'src/environments/environment';
import { appConfigService } from '../app-config/app-config.service';
import { boardService } from '../board/board.service';
import { eventService } from '../eventservice/event.service';
import { themeService } from '../theme/theme.service';
import { useEventEffect } from 'src/lib/useEventEffect';
import { useObservableValue } from 'src/lib/useObservable';
import { Configuration } from '../configuration/Configuration';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import { TuneTwoRailIcon } from '../shared/icons/TuneTwoRailIcon';
import { BoardType, type IBoard } from '../board/board.model';
import { SyncStatus } from '../board/SyncStatus';
import { boardEditing, type Transition } from '../board/board-editing';
import { syncController } from '../board/sync-controller';
import './Menu.css';

/** The lifecycle transitions the toolbar can offer; each shows only when the board's links offer it (INC-02c2). */
const TRANSITION_CONTROLS: readonly { transition: Transition; label: string; icon: string }[] = [
  { transition: 'publish', label: 'Publish board', icon: 'publish' },
  { transition: 'lock', label: 'Lock board', icon: 'lock' },
  { transition: 'unlock', label: 'Unlock board', icon: 'lock_open' },
  { transition: 'archive', label: 'Archive board', icon: 'archive' },
  { transition: 'discard', label: 'Discard draft', icon: 'delete_sweep' },
];

const STATE_NAMES: Readonly<Record<string, string>> = {
  DRAFT: 'Draft',
  PUBLISHED: 'Published',
  LOCKED: 'Locked',
  ARCHIVED: 'Archived',
};

/** Ported from armature-ui's MenuComponent (the top toolbar). */
export function Menu() {
  const navigate = useNavigate();
  const [boardExists, setBoardExists] = useState(false);
  const [agentPanelOpen, setAgentPanelOpen] = useState(false);
  const [configOpen, setConfigOpen] = useState(false);
  const editing = useObservableValue(boardEditing.view$, () => boardEditing.current());
  const isDark = useObservableValue(themeService.isDark$, () => themeService.isDark);
  const appTitle = useObservableValue(appConfigService.appTitle$, () => appConfigService.appTitle);

  function refreshBoardExists() {
    boardService.getLastSelectedBoard().subscribe((board: IBoard) => {
      setBoardExists(board?.id !== BoardType.EMPTYBOARDCOLLECTION);
    });
  }

  useEffect(() => {
    refreshBoardExists();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEventEffect(eventService.listenForBoardCreatedCompleteEvent(), () => refreshBoardExists());
  useEventEffect(eventService.listenForBoardDeletedCompleteEvent(), () => refreshBoardExists());
  useEventEffect(eventService.listenForBoardsChangedElsewhereEvent(), () => refreshBoardExists());
  useEventEffect(eventService.listenForCloseAgentPanelEvent(), () => setAgentPanelOpen(false));

  function toggleLibraryPanel() {
    eventService.emitLibraryMenuOpenEvent();
  }

  function toggleMenu() {
    eventService.emitBoardMenuSideNavClickEvent();
  }

  function toggleLayout() {
    eventService.emitBoardSideLayoutClickEvent();
  }

  function toggleAgentPanel() {
    if (agentPanelOpen) {
      eventService.emitCloseAgentPanelEvent();
      setAgentPanelOpen(false);
      return;
    }
    setAgentPanelOpen(true);
    eventService.emitOpenAgentPanelEvent();
  }

  function togglePaused() {
    boardService.togglePaused();
  }

  function fire(transition: Transition) {
    // A refused transition shows in the sync status; the board keeps the links it had.
    boardEditing.fire(transition).catch(() => undefined);
  }

  async function logout() {
    sessionStorage.removeItem(environment.sessionToken);
    await syncController.signOut();
    navigate('/login');
  }

  return (
    <>
      <AppBar position="static" className="app-toolbar">
        <Toolbar>
          {boardExists && (
            <Tooltip title="Open board menu">
              <IconButton className="example-icon" aria-label="Open board menu" onClick={toggleMenu}>
                <MatIcon>menu</MatIcon>
              </IconButton>
            </Tooltip>
          )}

          <span className="app-title">{appTitle}</span>
          <span className="example-spacer" />

          {!editing.paused && (
            <Tooltip title="Board settings">
              <IconButton className="example-icon config-toggle-icon" aria-label="Board settings" onClick={() => setConfigOpen(true)}>
                <TuneTwoRailIcon />
              </IconButton>
            </Tooltip>
          )}

          {editing.canChange && (
            <Tooltip title={boardExists ? 'Gadget library' : 'Create a board first'}>
              <span>
                <IconButton disabled={!boardExists} aria-label="Gadget library" onClick={toggleLibraryPanel}>
                  <MatIcon>playlist_add</MatIcon>
                </IconButton>
              </span>
            </Tooltip>
          )}

          {editing.canChange && (
            <Tooltip title={boardExists ? 'Board layout' : 'Create a board first'}>
              <span>
                <IconButton disabled={!boardExists} className="example-icon favorite-icon" aria-label="Board layout" onClick={toggleLayout}>
                  <MatIcon>dashboard</MatIcon>
                </IconButton>
              </span>
            </Tooltip>
          )}

          {boardExists && (editing.state === 'open' || editing.state === 'guarded') && (
            <Tooltip title={editing.paused ? 'Resume editing' : 'Pause editing on this screen'}>
              <IconButton
                className="example-icon"
                aria-label={editing.paused ? 'Resume editing' : 'Pause editing'}
                aria-pressed={editing.paused}
                onClick={togglePaused}
              >
                <MatIcon>{editing.paused ? 'edit_off' : 'edit'}</MatIcon>
              </IconButton>
            </Tooltip>
          )}

          {boardExists &&
            TRANSITION_CONTROLS.filter((control) => editing.actions.has(control.transition)).map((control) => (
              <Tooltip key={control.transition} title={control.label}>
                <IconButton className="example-icon" aria-label={control.label} onClick={() => fire(control.transition)}>
                  <MatIcon>{control.icon}</MatIcon>
                </IconButton>
              </Tooltip>
            ))}

          {boardExists && editing.boardState && (
            <span className="board-state" role="status" aria-label="Board state">
              {STATE_NAMES[editing.boardState] ?? editing.boardState}
            </span>
          )}

          <SyncStatus />

          <Tooltip title={agentPanelOpen ? 'Close assistant' : 'Open assistant'}>
            <IconButton
              className="example-icon"
              aria-label={agentPanelOpen ? 'Close assistant' : 'Open assistant'}
              onClick={toggleAgentPanel}
            >
              <MatIcon>auto_awesome</MatIcon>
            </IconButton>
          </Tooltip>

          <Tooltip title={isDark ? 'Switch to light mode' : 'Switch to dark mode'}>
            <IconButton
              className="example-icon"
              aria-label={isDark ? 'Switch to light mode' : 'Switch to dark mode'}
              onClick={() => themeService.toggleTheme()}
            >
              <MatIcon>{isDark ? 'light_mode' : 'dark_mode'}</MatIcon>
            </IconButton>
          </Tooltip>

          <Tooltip title="Help documentation">
            <IconButton
              className="example-icon"
              aria-label="Help documentation"
              component="a"
              href={environment.helpUrl}
              target="_blank"
              rel="noopener noreferrer"
            >
              <MatIcon>help_outline</MatIcon>
            </IconButton>
          </Tooltip>

          <Tooltip title="Log out">
            <IconButton className="example-icon favorite-icon" style={{ marginLeft: 20 }} aria-label="Log out" onClick={logout}>
              <MatIcon>logout</MatIcon>
            </IconButton>
          </Tooltip>
        </Toolbar>
      </AppBar>

      <Configuration open={configOpen} onClose={() => setConfigOpen(false)} />
    </>
  );
}
