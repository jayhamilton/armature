import { useState } from 'react';
import IconButton from '@mui/material/IconButton';
import Menu from '@mui/material/Menu';
import MenuItem from '@mui/material/MenuItem';
import Tooltip from '@mui/material/Tooltip';
import { commandOutcome, type CommandLink } from '@armature/core';
import { syncController } from 'src/app/board/sync-controller';
import { MatIcon } from 'src/app/shared/mat-icon/MatIcon';

/**
 * The commands a gadget offers now, from its data's `arm:command` links (INC-06d): a menu in the gadget's
 * header that runs the one chosen and says how it went. Nothing shows when the gadget offers none.
 */
export function CommandMenu({ commands, onOutcome }: { commands: readonly CommandLink[]; onOutcome: (line: string) => void }) {
  const [anchor, setAnchor] = useState<HTMLElement | null>(null);
  const [running, setRunning] = useState(false);
  if (commands.length === 0) return null;

  async function run(command: CommandLink) {
    setAnchor(null);
    setRunning(true);
    try {
      onOutcome(commandOutcome(command, { result: await syncController.capabilities().run(command) }));
    } catch (error) {
      onOutcome(commandOutcome(command, { error }));
    } finally {
      setRunning(false);
    }
  }

  return (
    <>
      <Tooltip title="Commands">
        <IconButton
          className="command-button"
          aria-label="Commands"
          aria-haspopup="menu"
          disabled={running}
          onClick={(event) => setAnchor(event.currentTarget)}
          size="small"
        >
          <MatIcon>more_vert</MatIcon>
        </IconButton>
      </Tooltip>
      <Menu anchorEl={anchor} open={anchor !== null} onClose={() => setAnchor(null)}>
        {commands.map((command) => (
          <MenuItem key={command.name} onClick={() => void run(command)}>
            {command.title}
          </MenuItem>
        ))}
      </Menu>
    </>
  );
}
