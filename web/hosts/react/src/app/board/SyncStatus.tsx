import { useEffect, useState } from 'react';
import Button from '@mui/material/Button';
import Tooltip from '@mui/material/Tooltip';
import { useObservableValue } from 'src/lib/useObservable';
import { ErrorPresenter } from '../shared/error-presenter/ErrorPresenter';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import { syncController, type SyncView } from './sync-controller';

/** What each state looks like, and what it says to someone who hovers or uses a screen reader. */
const LOOKS: Readonly<Record<SyncView['kind'], { icon: string; label: string; hint: string }>> = {
  standalone: { icon: 'devices', label: 'On this device', hint: 'Boards are kept in this browser only' },
  'signed-out': { icon: 'login', label: 'Sign in to sync', hint: 'Your changes are kept here and sync once you sign in' },
  syncing: { icon: 'sync', label: 'Syncing', hint: 'Sending your changes' },
  synced: { icon: 'cloud_done', label: 'Synced', hint: 'Every change is saved on the server' },
  offline: { icon: 'cloud_off', label: 'Offline', hint: 'Your changes are kept here and sync when you are back online' },
  conflict: { icon: 'sync_problem', label: 'Sync conflict', hint: 'A board changed somewhere else; choose what to keep' },
  error: { icon: 'error_outline', label: 'Sync error', hint: 'The server refused a change; see what happened' },
};

/**
 * The plan's sync status indicator (principle 6, "Offline is a state"), driven by core's sync machine
 * through the sync controller. Where the person can do something (sign in, resolve a conflict), it is a
 * button; a conflict or an error opens the ErrorPresenter with the remedies.
 */
export function SyncStatus() {
  const view = useObservableValue(syncController.view$, () => ({ kind: 'standalone' }) as SyncView);
  const [open, setOpen] = useState(false);
  const [subject, setSubject] = useState<string>();
  const look = LOOKS[view.kind];
  const trouble = 'problem' in view ? view : undefined;
  const boardId = trouble?.boardId;

  useEffect(() => {
    if (boardId) void syncController.titleOf(boardId).then((title) => setSubject(title && `Board: ${title}`));
  }, [boardId]);

  function act() {
    if (view.kind === 'signed-out') syncController.signIn();
    else setOpen(true);
  }

  function remedy(run: (id: string) => Promise<void>) {
    return () => {
      setOpen(false);
      if (boardId) void run(boardId);
    };
  }

  const actionable = view.kind === 'signed-out' || trouble !== undefined;
  const content = (
    <>
      <MatIcon style={{ fontSize: 20 }}>{look.icon}</MatIcon>
      <span className="sync-label" style={{ marginLeft: 6 }}>{look.label}</span>
    </>
  );

  return (
    <span role="status" aria-label="Sync status" className={view.kind === 'synced' ? 'sync-status sync-quiet' : 'sync-status'}>
      <Tooltip title={look.hint}>
        {actionable ? (
          <Button color="inherit" size="small" onClick={act}>
            {content}
          </Button>
        ) : (
          <span style={{ display: 'inline-flex', alignItems: 'center', fontSize: '0.85rem', padding: '0 8px' }}>{content}</span>
        )}
      </Tooltip>
      {open && trouble && (
        <ErrorPresenter
          problem={trouble.problem}
          subject={subject}
          remedies={
            view.kind === 'conflict'
              ? [{ label: 'Reapply my changes', run: remedy((id) => syncController.reapply(id)) }]
              : [{ label: 'Discard my changes', run: remedy((id) => syncController.reload(id)) }]
          }
          onLink={(action) => {
            if (action.relation !== 'current') return false;
            remedy((id) => syncController.reload(id))();
            return true;
          }}
          onClose={() => setOpen(false)}
        />
      )}
    </span>
  );
}
