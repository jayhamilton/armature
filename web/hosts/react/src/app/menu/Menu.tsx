import { useState } from 'react';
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
import { eventService } from '../eventservice/event.service';
import { AppearanceDialog } from '../theme/AppearanceDialog';
import { useEventEffect } from 'src/lib/useEventEffect';
import { useObservableValue } from 'src/lib/useObservable';
import { Configuration } from '../configuration/Configuration';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import { TuneTwoRailIcon } from '../shared/icons/TuneTwoRailIcon';
import { SyncStatus } from '../board/SyncStatus';
import { boardEditing } from '../board/board-editing';
import { syncController } from '../board/sync-controller';
import { BoardSwitcher } from '../board-switcher/BoardSwitcher';
import './Menu.css';

/**
 * The app bar: the boards, and what concerns the whole app, whichever board is open (INC-11c, INC-16a). What concerns the board on
 * screen is beside its title, in BoardBanner. Ported from armature-ui's MenuComponent.
 */
export function Menu() {
  const navigate = useNavigate();
  const [agentPanelOpen, setAgentPanelOpen] = useState(false);
  const [configOpen, setConfigOpen] = useState(false);
  const [accountAnchor, setAccountAnchor] = useState<HTMLElement | null>(null);
  const editing = useObservableValue(boardEditing.view$, () => boardEditing.current());
  const [appearanceOpen, setAppearanceOpen] = useState(false);
  const appTitle = useObservableValue(appConfigService.appTitle$, () => appConfigService.appTitle);
  const appSubtitle = useObservableValue(appConfigService.appSubtitle$, () => appConfigService.appSubtitle);

  useEventEffect(eventService.listenForCloseAgentPanelEvent(), () => setAgentPanelOpen(false));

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
          <span className="app-title">
            <svg className="app-logo" viewBox="0 0 48 48" width={24} height={24} fill="none" stroke="currentColor" strokeWidth={5} strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M7.5 18V7.5H18M30 7.5h10.5V18M40.5 30v10.5H30M18 40.5H7.5V30" /></svg>
            <span className="app-name">{appTitle}</span>
            {appSubtitle && <span className="app-subtitle">{appSubtitle}</span>}
          </span>
          <BoardSwitcher />
          <span className="example-spacer" />

          <SyncStatus />

          <Tooltip title={agentPanelOpen ? 'Close assistant' : 'Open assistant'}>
            <Button
              className="assistant-button"
              variant="contained"
              disableElevation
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
                setAppearanceOpen(true);
              }}
            >
              <ListItemIcon>
                <MatIcon>palette</MatIcon>
              </ListItemIcon>
              Appearance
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
      <AppearanceDialog open={appearanceOpen} onClose={() => setAppearanceOpen(false)} />
    </>
  );
}
