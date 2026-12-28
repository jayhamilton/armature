import Button from '@mui/material/Button';
import { useEffect, useState } from 'react';
import {
  compositionActions,
  describeChange,
  describeFields,
  presentProblem,
  ProblemError,
  type BoardCompositionResource,
  type CompositionAction,
} from '@armature/core';
import { syncController } from '../board/sync-controller';
import type { PartCardProps } from './partCardRegistry';

// Labels match the Angular host's card, so one conformance test reads both hosts.
const ACTION_LABELS: Record<CompositionAction, string> = { apply: 'Apply', reject: 'Reject', undo: 'Undo' };
const STATE_LABELS: Record<BoardCompositionResource['state'], string> = {
  PROPOSED: 'Proposed',
  APPLIED: 'Applied',
  REJECTED: 'Rejected',
  UNDONE: 'Undone',
};

function linkTitle(composition: BoardCompositionResource, action: CompositionAction): string | undefined {
  return (composition._links?.[`arm:${action}`] as { title?: string } | undefined)?.title;
}

/**
 * A board the assistant proposed (SPEC-INC-03, 03d): the diff in plain words, and one button for each
 * transition the composition's links offer. Nothing changes on a board until the person presses Apply;
 * the backend applies the whole board at once, and Undo puts it back as a new change.
 */
export function BoardCompositionCard({ part }: PartCardProps) {
  const [composition, setComposition] = useState<BoardCompositionResource>();
  const [failure, setFailure] = useState<string>();
  const [working, setWorking] = useState(false);
  const href = part.compositionHref;
  const alreadyApplied = part.compositionApplied === true;

  useEffect(() => {
    // The assistant changed the board on the server, so this browser's copy catches up.
    if (alreadyApplied) syncController.refresh().catch(() => undefined);
  }, [alreadyApplied, href]);

  useEffect(() => {
    if (!href) return;
    let current = true;
    syncController
      .compositions()
      .load(href)
      .then((loaded) => current && setComposition(loaded))
      .catch((error: unknown) => current && setFailure(describeFailure(error)));
    return () => {
      current = false;
    };
  }, [href]);

  async function take(action: CompositionAction) {
    if (!composition) return;
    setWorking(true);
    setFailure(undefined);
    try {
      const next = await syncController.compositions().take(composition, action);
      setComposition(next);
      if (action !== 'reject') await syncController.refresh();
    } catch (error) {
      setFailure(describeFailure(error));
    } finally {
      setWorking(false);
    }
  }

  return (
    <div className="agent-panel-component-card agent-panel-composition" data-testid="board-composition">
      <div className="agent-panel-component-label">
        {alreadyApplied ? 'Changed on your board' : composition?.newBoard ? 'Proposed new board' : 'Proposed board changes'}
      </div>
      {!composition && !failure && <p>Loading the proposal…</p>}
      {composition && (
        <>
          <div className="agent-panel-composition-title">
            <span className="agent-panel-gadget-title">{composition.proposal.title}</span>
            <span className="agent-panel-applied-badge">{STATE_LABELS[composition.state]}</span>
          </div>
          <ul className="agent-panel-composition-changes">
            {composition.changes.map((change, index) => (
              <li key={index}>
                {describeChange(change)}
                {describeFields(change).map((field) => (
                  <dl key={field.label} className="agent-panel-field-change">
                    <dt>{field.label}, before</dt>
                    <dd className="agent-panel-field-before">{field.from || 'Empty'}</dd>
                    <dt>{field.label}, now</dt>
                    <dd>{field.to || 'Empty'}</dd>
                  </dl>
                ))}
              </li>
            ))}
          </ul>
          <div className="agent-panel-composition-actions">
            {compositionActions(composition).map((action) => (
              <Button
                key={action}
                variant={action === 'apply' ? 'contained' : 'outlined'}
                disabled={working}
                title={linkTitle(composition, action)}
                onClick={() => void take(action)}
              >
                {ACTION_LABELS[action]}
              </Button>
            ))}
          </div>
        </>
      )}
      {failure && (
        <p className="agent-panel-composition-failure" role="alert">
          {failure}
        </p>
      )}
    </div>
  );
}

function describeFailure(error: unknown): string {
  if (error instanceof ProblemError) {
    const presented = presentProblem(error.problem);
    return presented.detail ? `${presented.title}. ${presented.detail}` : presented.title;
  }
  return "Sorry, I couldn't reach the board proposal. Please try again.";
}
