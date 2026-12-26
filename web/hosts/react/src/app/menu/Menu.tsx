import { useEffect, useState } from 'react';
import AppBar from '@mui/material/AppBar';
import Button from '@mui/material/Button';
import IconButton from '@mui/material/IconButton';
import ListItemIcon from '@mui/material/ListItemIcon';
import MenuItem from '@mui/material/MenuItem';
import MuiMenu from '@mui/material/Menu';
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
import { boardEditing } from '../board/board-editing';
import { syncController } from '../board/sync-controller';
import './Menu.css';

/**
 * The app bar: what concerns the whole app, whichever board is open (INC-11c). What concerns the board on
 * screen is beside its title, in BoardBanner. Ported from armature-ui's MenuComponent.
 */
export function Menu() {
  const navigate = useNavigate();
  const [boardExists, setBoardExists] = useState(false);
  const [agentPanelOpen, setAgentPanelOpen] = useState(false);
  const [configOpen, setConfigOpen] = useState(false);
  const [accountAnchor, setAccountAnchor] = useState<HTMLElement | null>(null);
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

  function toggleMenu() {
    eventService.emitBoardMenuSideNavClickEvent();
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

          <SyncStatus />

          <Tooltip title={agentPanelOpen ? 'Close assistant' : 'Open assistant'}>
            <Button
              color="inherit"
              aria-label={agentPanelOpen ? 'Close assistant' : 'Open assistant'}
              onClick={toggleAgentPanel}
              startIcon={<MatIcon>auto_awesome</MatIcon>}
            >
              <span className="bar-label">Assistant</span>
            </Button>
          </Tooltip>

          {!editing.paused && (
            <Tooltip title="Boards, endpoints, capabilities, and the app itself" describeChild>
              <Button color="inherit" aria-label="Settings" onClick={() => setConfigOpen(true)} startIcon={<TuneTwoRailIcon />}>
                <span className="bar-label">Settings</span>
              </Button>
            </Tooltip>
          )}

          <Tooltip title="Help documentation">
            <Button
              color="inherit"
              aria-label="Help documentation"
              component="a"
              href={environment.helpUrl}
              target="_blank"
              rel="noopener noreferrer"
              startIcon={<MatIcon>help_outline</MatIcon>}
            >
              <span className="bar-label">Help</span>
            </Button>
          </Tooltip>

          <Tooltip title="Account">
            <IconButton
              aria-label="Account"
              aria-haspopup="menu"
              aria-expanded={accountAnchor !== null}
              onClick={(event) => setAccountAnchor(event.currentTarget)}
            >
              <MatIcon>account_circle</MatIcon>
            </IconButton>
          </Tooltip>
          <MuiMenu anchorEl={accountAnchor} open={accountAnchor !== null} onClose={() => setAccountAnchor(null)}>
            <MenuItem
              onClick={() => {
                setAccountAnchor(null);
                themeService.toggleTheme();
              }}
            >
              <ListItemIcon>
                <MatIcon>{isDark ? 'light_mode' : 'dark_mode'}</MatIcon>
              </ListItemIcon>
              {isDark ? 'Switch to light mode' : 'Switch to dark mode'}
            </MenuItem>
            <MenuItem onClick={logout}>
              <ListItemIcon>
                <MatIcon>logout</MatIcon>
              </ListItemIcon>
              Log out
            </MenuItem>
          </MuiMenu>
        </Toolbar>
      </AppBar>

      <Configuration open={configOpen} onClose={() => setConfigOpen(false)} />
    </>
  );
}
