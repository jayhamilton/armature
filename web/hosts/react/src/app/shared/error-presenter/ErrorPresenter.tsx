import Button from '@mui/material/Button';
import Dialog from '@mui/material/Dialog';
import DialogActions from '@mui/material/DialogActions';
import DialogContent from '@mui/material/DialogContent';
import DialogTitle from '@mui/material/DialogTitle';
import { explainProblemPrompt, presentProblem, type Problem, type ProblemAction } from '@armature/core';
import { eventService } from '../../eventservice/event.service';
import { MatIcon } from '../mat-icon/MatIcon';

/** A remedy the host offers beside the problem's own links, such as "Reapply my changes". */
export interface HostRemedy {
  readonly label: string;
  readonly run: () => void;
}

/**
 * The plan's `ErrorPresenter` for React (INC-01d3): draws what core's `presentProblem` makes of an
 * RFC 9457 problem. The title and detail, any field errors, and one button per remedy: the host's own
 * first, then the problem's links. A link the host knows how to carry out (`current`, say) goes to
 * `onLink`; any other opens its page, so a new remedy from the server shows up with no change here.
 * *Ask the assistant* (INC-03d) closes the dialog and asks the assistant panel what the problem means.
 */
export function ErrorPresenter({
  problem,
  subject,
  remedies = [],
  onLink,
  onClose,
}: {
  problem: Problem | undefined;
  /** What the problem is about, for example the board's title. */
  subject?: string;
  remedies?: readonly HostRemedy[];
  /** Carries out a link the host handles itself; return false to open the link's page instead. */
  onLink?: (action: ProblemAction) => boolean;
  onClose: () => void;
}) {
  if (!problem) return null;
  const presented = presentProblem(problem);

  function follow(action: ProblemAction) {
    if (onLink?.(action)) return;
    window.open(action.href, '_blank', 'noopener');
  }

  function askAssistant() {
    if (!problem) return;
    onClose();
    eventService.emitAskAssistantEvent(explainProblemPrompt(problem, subject));
  }

  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth aria-labelledby="error-presenter-title">
      <DialogTitle id="error-presenter-title" sx={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
        <MatIcon style={{ color: 'var(--app-error)' }}>sync_problem</MatIcon>
        {presented.title}
      </DialogTitle>
      <DialogContent>
        {subject && <p style={{ marginTop: 0, fontWeight: 500 }}>{subject}</p>}
        {presented.detail && <p>{presented.detail}</p>}
        {presented.fieldErrors.length > 0 && (
          <ul>
            {presented.fieldErrors.map((error) => (
              <li key={error.pointer}>
                <code>{error.pointer}</code>: {error.detail}
              </li>
            ))}
          </ul>
        )}
        {presented.code && <p style={{ color: '#777', fontSize: '0.8rem' }}>Code: {presented.code}</p>}
      </DialogContent>
      <DialogActions sx={{ flexWrap: 'wrap', gap: '8px' }}>
        {remedies.map((remedy, index) => (
          <Button key={remedy.label} variant={index === 0 ? 'contained' : 'outlined'} onClick={remedy.run}>
            {remedy.label}
          </Button>
        ))}
        {presented.actions.map((action) => (
          <Button key={action.relation} variant="outlined" onClick={() => follow(action)}>
            {action.label}
          </Button>
        ))}
        <Button variant="outlined" startIcon={<MatIcon>smart_toy</MatIcon>} onClick={askAssistant}>
          Ask the assistant
        </Button>
        <Button onClick={onClose}>Close</Button>
      </DialogActions>
    </Dialog>
  );
}
