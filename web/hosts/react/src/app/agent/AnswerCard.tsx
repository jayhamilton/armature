import Button from '@mui/material/Button';
import { createElement, useEffect, useMemo, useState } from 'react';
import { defineGadgetElement } from '@armature/elements';
import {
  answerConfig,
  canPin,
  presentProblem,
  ProblemError,
  type AnswerResource,
  type PinnedAnswerResource,
} from '@armature/core';
import { syncController } from '../board/sync-controller';
import type { PartCardProps } from './partCardRegistry';
import { reactAgentActions } from './reactAgentActions';

// Labels match the Angular host's card, so one conformance test reads both hosts.
const STATE_LABELS: Record<PinnedAnswerResource['state'], string> = {
  FRESH: 'Up to date',
  STALE: 'Out of date',
  REFRESHING: 'Refreshing',
  FAILED: 'Refresh failed',
};

/**
 * An answer from the assistant (SPEC-INC-05, 05c): the answer's gadget drawn by its shared element from
 * the data the answer read, and Pin while the answer's links offer it. Pinning puts the gadget on the
 * board on screen (or the backend's default board) and keeps it current there; the card then says where.
 */
export function AnswerCard({ part }: PartCardProps) {
  const [answer, setAnswer] = useState<AnswerResource>();
  const [pinned, setPinned] = useState<PinnedAnswerResource>();
  const [boardTitle, setBoardTitle] = useState<string>();
  const [tag, setTag] = useState<string>();
  const [failure, setFailure] = useState<string>();
  const [working, setWorking] = useState(false);
  const href = part.answerHref;
  const config = useMemo(() => (answer ? answerConfig(answer) : undefined), [answer]);

  useEffect(() => {
    if (!href) return;
    let current = true;
    const answers = syncController.answers();
    answers
      .load(href)
      .then(async (loaded) => {
        if (!current) return;
        setAnswer(loaded);
        const found = await answers.pinnedFrom(loaded);
        if (current && found) await showPinned(found);
      })
      .catch((error: unknown) => current && setFailure(describeFailure(error)));
    return () => {
      current = false;
    };
    // showPinned only sets state; it is the same for every render.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [href]);

  useEffect(() => {
    if (!answer) return;
    let live = true;
    void defineGadgetElement(answer.gadget.type).then((defined) => live && setTag(defined));
    return () => {
      live = false;
    };
  }, [answer]);

  async function showPinned(found: PinnedAnswerResource) {
    setPinned(found);
    setBoardTitle(await syncController.titleOf(found.board.id));
  }

  async function pin() {
    if (!answer) return;
    setWorking(true);
    setFailure(undefined);
    try {
      const board = await reactAgentActions.getSelectedBoard().catch(() => undefined);
      const boardId = board?.id === undefined ? undefined : await syncController.boardIdOf(board.id);
      const made = await syncController.answers().pin(answer, boardId);
      await syncController.refresh();
      await showPinned(made);
      setAnswer(await syncController.answers().load(answer.href));
    } catch (error) {
      setFailure(describeFailure(error));
    } finally {
      setWorking(false);
    }
  }

  return (
    <div className="agent-panel-component-card agent-panel-answer" data-testid="answer">
      <div className="agent-panel-component-label">Answer</div>
      {!answer && !failure && <p>Loading the answer…</p>}
      {answer && (
        <>
          <div className="agent-panel-composition-title">
            <span className="agent-panel-gadget-title">{answer.gadget.title}</span>
            {pinned && <span className="agent-panel-applied-badge">{STATE_LABELS[pinned.state]}</span>}
          </div>
          <div className="agent-panel-answer-gadget">
            {tag ? createElement(tag, { config, data: pinned?.value ?? answer.value }) : null}
          </div>
          {pinned && <p className="agent-panel-answer-pinned">Pinned to {boardTitle ?? 'a board'}</p>}
          {canPin(answer) && (
            <div className="agent-panel-composition-actions">
              <Button variant="contained" disabled={working} onClick={() => void pin()}>
                Pin to board
              </Button>
            </div>
          )}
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
  return "Sorry, I couldn't reach the answer. Please try again.";
}
