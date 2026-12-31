import { useEffect, useRef, useState } from 'react';
import Button from '@mui/material/Button';
import IconButton from '@mui/material/IconButton';
import ListItemIcon from '@mui/material/ListItemIcon';
import Menu from '@mui/material/Menu';
import MenuItem from '@mui/material/MenuItem';
import Tooltip from '@mui/material/Tooltip';
import { boardCommands, boardStateName, type BoardCommand, type CommandConfirmation } from '@armature/core';
import { boardEditing } from '../board/board-editing';
import { boardOnScreen } from '../board/board-on-screen';
import { boardService } from '../board/board.service';
import { eventService } from '../eventservice/event.service';
import { useEventEffect } from 'src/lib/useEventEffect';
import { useObservableValue } from 'src/lib/useObservable';
import { ConfirmDialog } from '../shared/confirm-dialog/ConfirmDialog';
import { ShareDialog } from './ShareDialog';
import { BannerPicture } from './BannerPicture';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import type { IBoard } from '../board/board.model';
import './BoardBanner.css';

/**
 * What the person may do with the board on screen, from its links (INC-02c2, INC-11c): add to it, lay it
 * out, its next step, and a menu with the rest.
 */
function BoardBar({ boardTitle }: { boardTitle: string }) {
  const editing = useObservableValue(boardEditing.view$, () => boardEditing.current());
  const [moreAnchor, setMoreAnchor] = useState<HTMLElement | null>(null);
  // Kept after closing, so the dialog does not go blank while it fades out.
  const [asked, setAsked] = useState<{ command: BoardCommand; boardId?: number; data: CommandConfirmation }>();
  const [asking, setAsking] = useState(false);
  // The board the Share dialog is for; kept while the dialog fades out.
  const [sharing, setSharing] = useState<{ open: boolean; boardId?: number }>({ open: false });
  const { main, more } = boardCommands(editing);

  function choose(command: BoardCommand) {
    setMoreAnchor(null);
    if (!command.confirm) {
      run(command);
      return;
    }
    setAsked({ command, boardId: boardOnScreen.current()?.id, data: command.confirm(boardTitle) });
    setAsking(true);
  }

  function confirmed() {
    setAsking(false);
    // The answer is about the board asked about, not one that took its place meanwhile.
    if (asked && asked.boardId === boardOnScreen.current()?.id) run(asked.command);
  }

  function run({ name }: BoardCommand) {
    if (name === 'share') setSharing({ open: true, boardId: boardOnScreen.current()?.id });
    else if (name === 'pause' || name === 'resume') boardService.togglePaused();
    // A refused transition shows in the sync status; the board keeps the links it had.
    else boardEditing.fire(name).catch(() => undefined);
  }

  return (
    <div className="board-bar" role="toolbar" aria-label="Board">
      {editing.boardState && (
        <span className="board-state" role="status" aria-label="Board state">
          {boardStateName(editing.boardState)}
        </span>
      )}

      {editing.canChange && (
        <>
          <Button aria-label="Add gadget" onClick={() => eventService.emitLibraryMenuOpenEvent()} startIcon={<MatIcon>add</MatIcon>}>
            <span className="bar-label">Add gadget</span>
          </Button>
          <Button aria-label="Layout" onClick={() => eventService.emitBoardSideLayoutClickEvent()} startIcon={<MatIcon>view_quilt</MatIcon>}>
            <span className="bar-label">Layout</span>
          </Button>
        </>
      )}

      {main && (
        <Button variant="contained" disableElevation aria-label={main.label} onClick={() => choose(main)} startIcon={<MatIcon>{main.icon}</MatIcon>}>
          <span className="bar-label">{main.shortLabel}</span>
        </Button>
      )}

      {more.length > 0 && (
        <>
          <Tooltip title="More board actions">
            <IconButton
              aria-label="More board actions"
              aria-haspopup="menu"
              aria-expanded={moreAnchor !== null}
              onClick={(event) => setMoreAnchor(event.currentTarget)}
            >
              <MatIcon>more_vert</MatIcon>
            </IconButton>
          </Tooltip>
          <Menu anchorEl={moreAnchor} open={moreAnchor !== null} onClose={() => setMoreAnchor(null)}>
            {more.map((command) => (
              <MenuItem key={command.name} onClick={() => choose(command)}>
                <ListItemIcon>
                  <MatIcon>{command.icon}</MatIcon>
                </ListItemIcon>
                {command.label}
              </MenuItem>
            ))}
          </Menu>
        </>
      )}

      {asked && <ConfirmDialog open={asking} data={asked.data} onConfirm={confirmed} onCancel={() => setAsking(false)} />}
      <ShareDialog
        open={sharing.open}
        boardId={sharing.boardId}
        boardTitle={boardTitle}
        onClose={() => setSharing((last) => ({ ...last, open: false }))}
      />
    </div>
  );
}

/** The board's name and, beside it, its bar. Ported from armature-ui's BoardBannerComponent. */

/** Today as a report's dateline writes it, such as "Thursday, December 31, 2026", in the person's own language. */
function today(): string {
  return new Date().toLocaleDateString(undefined, { weekday: 'long', month: 'long', day: 'numeric', year: 'numeric' });
}

export function BoardBanner() {
  const [boardTitle, setBoardTitle] = useState('');
  const [boardDescription, setBoardDescription] = useState('');
  const [board, setBoard] = useState<IBoard>();
  const currentBoardId = useRef<number | undefined>(undefined);

  function applyBoard(board: IBoard) {
    currentBoardId.current = board.id;
    setBoard(board);
    setBoardTitle(board.title);
    setBoardDescription(board.description || '');
  }

  function clearBoard() {
    currentBoardId.current = undefined;
    setBoard(undefined);
    setBoardTitle('');
    setBoardDescription('');
  }

  useEffect(() => {
    boardService.getLastSelectedBoard().subscribe((board) => {
      if (board?.title) applyBoard(board);
    });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEventEffect(eventService.listenForBoardSelectedEvent(), (event) => {
    boardService.getBoardById(event.data).subscribe((board) => {
      if (board?.title) applyBoard(board);
    });
  });

  useEventEffect(eventService.listenForBoardCreatedCompleteEvent(), () => {
    boardService.getLastSelectedBoard().subscribe((board) => {
      if (board?.title) applyBoard(board);
    });
  });

  useEventEffect(eventService.listenForBoardUpdateNameDescriptionRequestEvent(), (event) => {
    if (event.data['id'] === currentBoardId.current) {
      setBoardTitle(event.data['title']);
      setBoardDescription(event.data['description'] || '');
    }
  });

  function showLastSelectedBoard() {
    boardService.getLastSelectedBoard().subscribe((board) => {
      if (board?.title) {
        applyBoard(board);
      } else {
        clearBoard();
      }
    });
  }

  useEventEffect(eventService.listenForBoardDeletedCompleteEvent(), () => showLastSelectedBoard());
  useEventEffect(eventService.listenForBoardsChangedElsewhereEvent(), () => showLastSelectedBoard());

  if (!boardTitle) return null;

  return (
    <div className="board-banner">
      <div className="banner-text">
        {/* The day, above the title, as a report dates itself; shown by the Report theme (SPEC-INC-21, 21c). */}
        <span className="banner-kicker">{today()}</span>
        <span className="banner-title">{boardTitle}</span>
        {boardDescription && <span className="banner-description">{boardDescription}</span>}
      </div>
      {board && <BannerPicture board={board} onChosen={(illustration) => setBoard({ ...board, illustration })} />}
      <BoardBar boardTitle={boardTitle} />
    </div>
  );
}
