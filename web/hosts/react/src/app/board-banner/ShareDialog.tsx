import { useEffect, useState } from 'react';
import Button from '@mui/material/Button';
import Dialog from '@mui/material/Dialog';
import DialogActions from '@mui/material/DialogActions';
import DialogContent from '@mui/material/DialogContent';
import DialogTitle from '@mui/material/DialogTitle';
import TextField from '@mui/material/TextField';
import {
  BOARD_ROLES,
  memberLabel,
  ProblemError,
  type BoardRoleId,
  type ShareRow,
  type SharingTarget,
  type SharingView,
} from '@armature/core';
import { syncController } from '../board/sync-controller';
import { boardRepository } from '../board/synced-board.repository';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import './ShareDialog.css';

/** What went wrong, in words: a refusal's own detail, or that the server could not be reached. */
function reason(error: unknown): string {
  if (error instanceof ProblemError) return error.problem.detail ?? error.problem.title ?? 'The server refused the change.';
  return 'The server could not be reached. Nothing was changed.';
}

/**
 * Who a board is shared with, sharing it, and taking a share back (SPEC-SHARE-01), straight with the server.
 * Opened from the board bar's **Share board** command, which shows only when the board offers `arm:share`.
 */
export function ShareDialog({ open, boardId, boardTitle, onClose }: { open: boolean; boardId: number | undefined; boardTitle: string; onClose: () => void }) {
  const [target, setTarget] = useState<SharingTarget>();
  const [view, setView] = useState<SharingView>();
  const [person, setPerson] = useState('');
  const [role, setRole] = useState<BoardRoleId>('board-viewer');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!open || boardId === undefined) return;
    let current = true;
    setView(undefined);
    setError('');
    setPerson('');
    setRole('board-viewer');
    void (async () => {
      try {
        const found = await boardRepository.boards.sharingOf(boardId);
        if (!found) throw new Error('This board is not shared through a server.');
        const loaded = await syncController.sharing().view(found);
        if (!current) return;
        setTarget(found);
        setView(loaded);
      } catch (failure) {
        if (current) setError(failure instanceof ProblemError || failure instanceof TypeError ? reason(failure) : (failure as Error).message);
      }
    })();
    return () => {
      current = false;
    };
  }, [open, boardId]);

  async function change(step: () => Promise<unknown>) {
    if (!target) return;
    setBusy(true);
    setError('');
    try {
      await step();
      setView(await syncController.sharing().view(target));
      setPerson('');
    } catch (failure) {
      setError(reason(failure));
    } finally {
      setBusy(false);
    }
  }

  const share = () => change(() => syncController.sharing().share(target!, person, role));
  const remove = (row: ShareRow) => change(() => syncController.sharing().unshare(row.assignment));

  return (
    <Dialog open={open} onClose={onClose} maxWidth="sm" fullWidth aria-labelledby="share-dialog-title">
      <DialogTitle id="share-dialog-title" className="share-dialog-title">
        <MatIcon>share</MatIcon>
        Share board
      </DialogTitle>
      <DialogContent className="share-dialog-content">
        <p className="share-dialog-board">{boardTitle}</p>

        {view === undefined && !error && <p className="share-dialog-quiet">Loading who has a role...</p>}

        {view && (
          <>
            {view.rows.length === 0 ? (
              <p className="share-dialog-quiet">Not shared with anyone yet.</p>
            ) : (
              <ul className="share-list" aria-label="People with a role">
                {view.rows.map((row) => (
                  <li key={row.assignment.id} className="share-row">
                    <span className="share-who">
                      <span className="share-name">{row.name}</span>
                      {row.email && <span className="share-email">{row.email}</span>}
                    </span>
                    <span className="share-role">{row.roleName}</span>
                    <Button size="small" disabled={busy} aria-label={`Remove ${row.name}`} onClick={() => void remove(row)}>
                      Remove
                    </Button>
                  </li>
                ))}
              </ul>
            )}

            <div className="share-form">
              <TextField
                select
                size="small"
                label="Person"
                value={person}
                onChange={(event) => setPerson(event.target.value)}
                disabled={busy || view.offered.length === 0}
                slotProps={{ select: { native: true }, inputLabel: { shrink: true } }}
                className="share-person"
              >
                <option value="">{view.offered.length === 0 ? 'Everyone already has a role' : 'Choose a person'}</option>
                {view.offered.map((member) => (
                  <option key={member.id} value={member.id}>
                    {memberLabel(member)}
                  </option>
                ))}
              </TextField>
              <TextField
                select
                size="small"
                label="Role"
                value={role}
                onChange={(event) => setRole(event.target.value as BoardRoleId)}
                disabled={busy}
                slotProps={{ select: { native: true }, inputLabel: { shrink: true } }}
              >
                {BOARD_ROLES.map((option) => (
                  <option key={option.id} value={option.id}>
                    {option.name}
                  </option>
                ))}
              </TextField>
              <Button variant="contained" disableElevation disabled={busy || !person} onClick={() => void share()}>
                Share
              </Button>
            </div>
            <p className="share-dialog-quiet">To change someone's role, remove them and share again.</p>
          </>
        )}

        {error && (
          <p className="share-dialog-error" role="alert">
            {error}
          </p>
        )}
      </DialogContent>
      <DialogActions className="share-dialog-actions">
        <Button variant="outlined" onClick={onClose}>
          Done
        </Button>
      </DialogActions>
    </Dialog>
  );
}
