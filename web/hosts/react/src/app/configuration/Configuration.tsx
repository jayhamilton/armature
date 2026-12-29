import { useState } from 'react';
import Button from '@mui/material/Button';
import Dialog from '@mui/material/Dialog';
import DialogActions from '@mui/material/DialogActions';
import DialogContent from '@mui/material/DialogContent';
import DialogTitle from '@mui/material/DialogTitle';
import Tab from '@mui/material/Tab';
import Tabs from '@mui/material/Tabs';
import { settingsTabHelp } from '@armature/core';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import { SettingsHelp } from './SettingsHelp';
import { TabApplication } from './tab-application/TabApplication';
import { TabBoards } from './tab-boards/TabBoards';
import { TabEndpoints } from './tab-endpoints/TabEndpoints';
import { TabDatasets } from './tab-datasets/TabDatasets';
import { TabCapabilities } from './tab-capabilities/TabCapabilities';
import './Configuration.css';

const TABS = ['Application', 'Boards', 'Endpoints', 'Datasets', 'Capabilities'];

/** The dialog's one height, the same in the Angular host. */
const CONFIGURATION_HEIGHT = 'min(720px, calc(100vh - 64px))';

/**
 * Ported from armature-ui's ConfigurationComponent (the "Board settings" dialog).
 *
 * The dialog has one height whatever the tab shows: a dialog is centered, so one that took the height of its tab
 * jumped at the top and the bottom each time a tab changed. A tab with more than fits scrolls inside the dialog,
 * under the tab names, which stay in place.
 *
 * Each tab has a help link at the end of the tab names, named for the open tab. It opens the help side panel inside the
 * dialog, beside the tab, on that tab's page; the dialog keeps its size, and the tab's body makes room. While the panel is
 * open it follows the tab.
 */
export function Configuration({ open, onClose }: { open: boolean; onClose: () => void }) {
  const [tabIndex, setTabIndex] = useState(0);
  const [helpOpen, setHelpOpen] = useState(false);
  const help = settingsTabHelp(TABS[tabIndex]);

  function close() {
    setHelpOpen(false);
    onClose();
  }

  return (
    <Dialog open={open} onClose={close} maxWidth={false} slotProps={{ paper: { sx: { width: 1100, maxWidth: '95vw', height: CONFIGURATION_HEIGHT } } }}>
      <DialogTitle className="configuration-title">Configuration</DialogTitle>
      <DialogContent className="configuration-content">
        <div className="configuration-tab-row">
          <Tabs value={tabIndex} onChange={(_e, v) => setTabIndex(v)}>
            {TABS.map((label, index) => (
              <Tab key={label} label={label} id={`configuration-tab-${index}`} aria-controls="configuration-tabpanel" />
            ))}
          </Tabs>
          <Button
            className="configuration-help-link"
            size="small"
            startIcon={<MatIcon>help_outline</MatIcon>}
            aria-expanded={helpOpen}
            aria-controls="configuration-help"
            onClick={() => setHelpOpen((was) => !was)}
          >
            Help with {TABS[tabIndex]}
          </Button>
        </div>

        <div className="configuration-panes">
          <div
            className="configuration-tab-body"
            role="tabpanel"
            id="configuration-tabpanel"
            aria-labelledby={`configuration-tab-${tabIndex}`}
          >
            {tabIndex === 0 && <TabApplication />}
            {tabIndex === 1 && <TabBoards onBoardAdd={close} />}
            {tabIndex === 2 && <TabEndpoints />}
            {tabIndex === 3 && <TabDatasets />}
            {tabIndex === 4 && <TabCapabilities />}
          </div>
          {helpOpen && <SettingsHelp id="configuration-help" topic={help} onClose={() => setHelpOpen(false)} />}
        </div>
      </DialogContent>
      <DialogActions className="configuration-actions">
        <Button color="primary" onClick={close}>
          Close
        </Button>
      </DialogActions>
    </Dialog>
  );
}
