import { useCallback, useEffect, useLayoutEffect, useRef, useState, type CSSProperties } from 'react';
import IconButton from '@mui/material/IconButton';
import ListItemIcon from '@mui/material/ListItemIcon';
import Menu from '@mui/material/Menu';
import MenuItem from '@mui/material/MenuItem';
import Tooltip from '@mui/material/Tooltip';
import { boardService } from '../board/board.service';
import { Hiearchy, type IBoard } from '../board/board.model';
import { eventService } from '../eventservice/event.service';
import { useEventEffect } from 'src/lib/useEventEffect';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import './BoardSwitcher.css';

/**
 * The boards, as tabs in the top bar (INC-16a): the one on screen is underlined. When they do not all fit, the tabs
 * scroll sideways and a menu lists every board.
 */
export function BoardSwitcher() {
  const [boards, setBoards] = useState<IBoard[]>([]);
  const [selected, setSelected] = useState<number>();
  const [mark, setMark] = useState<{ left: number; width: number }>();
  const [overflowing, setOverflowing] = useState(false);
  const [listAnchor, setListAnchor] = useState<HTMLElement | null>(null);
  const tabs = useRef<HTMLDivElement>(null);

  function load() {
    boardService.getBoardCollection().subscribe(({ boardList }) => {
      setBoards(boardList.filter((board) => board.relationship === Hiearchy.PARENT));
    });
    // The board on screen is always the last selected one, also after making or deleting a board.
    boardService.getLastSelectedBoard().subscribe((board) => {
      if (board?.id != null) setSelected(board.id);
    });
  }

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);
  useEventEffect(eventService.listenForBoardCreatedCompleteEvent(), load);
  useEventEffect(eventService.listenForBoardDeletedCompleteEvent(), load);
  useEventEffect(eventService.listenForBoardsChangedElsewhereEvent(), load);
  useEventEffect(eventService.listenForBoardUpdateNameDescriptionRequestEvent(), load);
  useEventEffect(eventService.listenForBoardSelectedEvent(), (event) => setSelected(event.data));

  const measure = useCallback(() => {
    const strip = tabs.current;
    if (!strip) return;
    const current = strip.querySelector<HTMLElement>('[aria-current]');
    const next = current ? { left: current.offsetLeft, width: current.offsetWidth } : undefined;
    setMark((was) => (was?.left === next?.left && was?.width === next?.width ? was : next));
    setOverflowing(strip.scrollWidth > strip.clientWidth + 1);
  }, []);

  useLayoutEffect(() => {
    measure();
    const strip = tabs.current;
    const current = strip?.querySelector<HTMLElement>('[aria-current]');
    if (strip && current) strip.scrollTo({ left: current.offsetLeft - Math.max(0, strip.clientWidth - current.offsetWidth) / 2 });
  }, [boards, selected, overflowing, measure]);

  // The tabs change width with the window, with the bar's other buttons, and once the font has loaded.
  const hasBoards = boards.length > 0;
  useEffect(() => {
    const strip = tabs.current;
    if (!hasBoards || !strip) return;
    const observer = new ResizeObserver(measure);
    observer.observe(strip);
    for (const tab of strip.querySelectorAll('.board-switch')) observer.observe(tab);
    return () => observer.disconnect();
  }, [boards, hasBoards, measure]);

  function select(id: number) {
    setListAnchor(null);
    setSelected(id);
    eventService.emitBoardSelectedEvent({ data: id });
  }

  if (!hasBoards) return null;
  return (
    <>
      <nav className="board-switcher" aria-label="Boards">
        <div className="board-switches" ref={tabs}>
          {boards.map((board) => (
            <button
              key={board.id}
              type="button"
              className="board-switch"
              aria-current={board.id === selected ? 'page' : undefined}
              onClick={() => select(board.id)}
            >
              <MatIcon className="board-switch-icon">{board.icon || 'dashboard'}</MatIcon>
              <span>{board.title}</span>
            </button>
          ))}
          {mark && <span className="board-switch-mark" style={{ '--left': `${mark.left}px`, '--width': mark.width } as CSSProperties} />}
        </div>
      </nav>
      {overflowing && (
        <>
          <Tooltip title="All boards">
            <IconButton
              aria-label="All boards"
              aria-haspopup="menu"
              aria-expanded={listAnchor !== null}
              onClick={(event) => setListAnchor(event.currentTarget)}
            >
              <MatIcon>expand_more</MatIcon>
            </IconButton>
          </Tooltip>
          <Menu anchorEl={listAnchor} open={listAnchor !== null} onClose={() => setListAnchor(null)}>
            {boards.map((board) => (
              <MenuItem key={board.id} selected={board.id === selected} onClick={() => select(board.id)}>
                <ListItemIcon>
                  <MatIcon>{board.icon || 'dashboard'}</MatIcon>
                </ListItemIcon>
                {board.title}
              </MenuItem>
            ))}
          </Menu>
        </>
      )}
    </>
  );
}
