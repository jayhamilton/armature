import { useEffect, useState } from 'react';
import ListItemIcon from '@mui/material/ListItemIcon';
import Menu from '@mui/material/Menu';
import MenuItem from '@mui/material/MenuItem';
import Tooltip from '@mui/material/Tooltip';
import { pickableSources, type PickableSources } from '@armature/core';
import { showsShape } from '@armature/elements';
import { MatIcon } from '../mat-icon/MatIcon';
import { syncController } from '../../board/sync-controller';
import './DataSourcePicker.css';

/**
 * Stored as a gadget instance's dataSource property value. Not a dataset's id: the gadget shows the values typed in
 * its own form.
 */
const MANUAL = 'manual';

/**
 * Which dataset (if any) a gadget shows, among those its type can draw, plus the permanent Manual option (INC-14b).
 * The library calls the control `endpoint-picker`, which saved gadgets keep.
 */
export function DataSourcePicker({
  value,
  onChange,
  gadgetType,
}: {
  value: string | undefined;
  onChange: (value: string) => void;
  gadgetType: string;
}) {
  const current = value || MANUAL;
  const [anchor, setAnchor] = useState<HTMLElement | null>(null);
  const [sources, setSources] = useState<PickableSources | null>(null);

  useEffect(() => {
    let live = true;
    pickableSources(syncController, current === MANUAL ? undefined : current, (shape) => showsShape(gadgetType, shape)).then(
      (found) => live && setSources(found),
      // No backend, or no session: only Manual, rather than breaking the gadget's whole form.
      () => live && setSources({ choices: [], pickedName: undefined })
    );
    return () => {
      live = false;
    };
  }, [current, gadgetType]);

  const picked = sources?.choices.find(({ id }) => id === current)?.name ?? sources?.pickedName;
  const label = current === MANUAL ? 'Manual' : (picked ?? (sources ? 'Not found' : '…'));

  function select(next: string) {
    onChange(next);
    setAnchor(null);
  }

  return (
    <div className="data-source-picker">
      <Tooltip title="Choose a data source">
        <button
          type="button"
          className="data-source-picker-trigger"
          aria-label={`Data source: ${label}`}
          onClick={(e) => setAnchor(e.currentTarget)}
        >
          <MatIcon className="data-source-picker-trigger-icon">{current === MANUAL ? 'edit_note' : 'cloud'}</MatIcon>
          <span className="data-source-picker-trigger-label">{label}</span>
        </button>
      </Tooltip>

      <Menu open={anchor != null} anchorEl={anchor} onClose={() => setAnchor(null)}>
        <MenuItem selected={current === MANUAL} onClick={() => select(MANUAL)}>
          <ListItemIcon>
            <MatIcon>edit_note</MatIcon>
          </ListItemIcon>
          Manual
        </MenuItem>
        {sources?.choices.map(({ id, name }) => (
          <MenuItem key={id} selected={current === id} onClick={() => select(id)}>
            <ListItemIcon>
              <MatIcon>cloud</MatIcon>
            </ListItemIcon>
            {name}
          </MenuItem>
        ))}
        {sources?.choices.length === 0 && (
          <div className="data-source-picker-empty">
            No dataset fits this gadget yet. Make one in Configuration, under Datasets.
          </div>
        )}
      </Menu>
    </div>
  );
}
