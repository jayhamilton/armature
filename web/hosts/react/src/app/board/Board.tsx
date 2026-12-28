import { type KeyboardEvent, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import {
  DndContext,
  DragOverlay,
  type DragMoveEvent,
  type DragStartEvent,
  PointerSensor,
  useSensor,
  useSensors,
} from '@dnd-kit/core';
import {
  describeSlot,
  type GadgetSlot,
  MOVE_INSTRUCTIONS,
  moveDirectionOf,
  moveToSlot,
  sameSlot,
  whatChanged,
  slotOf,
  stepSlot,
  columnSpans,
} from '@armature/core';
import Tab from '@mui/material/Tab';
import Tabs from '@mui/material/Tabs';
import { throttleTime } from 'rxjs/operators';
import { eventService, type IEvent } from '../eventservice/event.service';
import { boardOnScreen } from './board-on-screen';
import { boardService } from './board.service';
import { layoutService } from '../layout/layout.service';
import { themeService } from '../theme/theme.service';
import { useEventEffect } from 'src/lib/useEventEffect';
import { boardEditing } from './board-editing';
import { useObservableValue } from 'src/lib/useObservable';
import { animationService } from '../animation/animation.service';
import { BoardColumn } from './BoardColumn';
import { GadgetGhost } from './GadgetGhost';
import { focusMoveButton, type GadgetDrag, gadgetElement, instanceIdOf, slotUnderPointer } from './gadget-drag';
import { GadgetMoveContext, type GadgetMove } from './GadgetMoveContext';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import { BoardType, type IBoard } from './board.model';
import type { IGadget } from '../gadgets/common/gadget-common/gadget-base/gadget.model';
import './Board.css';

function columnDropId(rowIndex: number, columnIndex: number) {
  return `col-r${rowIndex}-c${columnIndex}`;
}

/** Ported from armature-ui's BoardComponent. */
export function Board() {
  const boardData = useObservableValue(boardOnScreen.board$, () => boardOnScreen.current());
  const locked = useObservableValue(boardService.locked$, () => boardService.isLocked());
  const isDark = useObservableValue(themeService.isDark$, () => themeService.isDark);
  const sensors = useSensors(useSensor(PointerSensor, { activationConstraint: { distance: 6 } }));

  function displayLastSelectedBoard() {
    boardService.getLastSelectedBoard().subscribe((board) => boardOnScreen.show(board));
  }

  function displayNavSelectedBoard(boardId: number) {
    boardService.getBoardById(boardId).subscribe((board) => boardOnScreen.show(board));
  }

  useEffect(() => {
    displayLastSelectedBoard();
  }, []);

  // What the board on screen offers comes from its links (INC-02c2).
  useEffect(() => {
    if (boardData && boardData.id !== BoardType.EMPTYBOARDCOLLECTION) void boardEditing.show(boardData.id);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [boardData?.id]);

  useEventEffect(eventService.listenForBoardCreatedCompleteEvent(), () => displayLastSelectedBoard());
  useEventEffect(eventService.listenForBoardDeletedCompleteEvent(), () => displayLastSelectedBoard());
  useEventEffect(eventService.listenForBoardsChangedElsewhereEvent(), () => showWhatChanged());
  useEventEffect(eventService.listenForBoardSelectedEvent(), (event: IEvent) =>
    displayNavSelectedBoard(event.data)
  );
  useEventEffect(eventService.listenForGadgetPropertyChangeEvents(), () => displayLastSelectedBoard());
  useEventEffect(eventService.listenForGadgetDeleteEvent(), () => displayLastSelectedBoard());

  /** Rows, columns, and widths change with the gadgets moving from where they were to where they go. */
  function changeLayout(mutate: (board: IBoard) => void) {
    animationService.beginLayoutFlip();
    boardOnScreen.change(mutate);
  }
  /** Changed by the assistant, or someone else (INC-16d): its gadgets move to their places, and what is new is pointed out. */
  const pointOut = useRef<readonly number[]>([]);
  function showWhatChanged() {
    boardService.getLastSelectedBoard().subscribe((board) => {
      const { gadgets, places } = whatChanged(boardOnScreen.current(), board);
      if (places) animationService.beginLayoutFlip();
      pointOut.current = gadgets;
      boardOnScreen.show(board);
    });
  }
  useLayoutEffect(() => {
    const gadgets = boardData?.rows?.flatMap((row) => row.columns.flatMap((column) => column.gadgets)).length;
    animationService.completeLayoutFlip(gadgets, pointOut.current);
    pointOut.current = [];
  }, [boardData]);

  useEventEffect(eventService.listenForLayoutChangeEvent(), (event: IEvent) => {
    changeLayout((next) => {
      layoutService.changeLayout(event, next);
    });
  });

  useEventEffect(eventService.listenForBoardWidthChangeEvent(), (event: IEvent) => {
    changeLayout((next) => {
      layoutService.updateBoardWidth(next, event.data.contentWidth);
    });
  });

  useEventEffect(eventService.listenForBoardAddRowEvent(), () => {
    changeLayout((next) => {
      layoutService.addRow(next);
    });
  });

  useEventEffect(eventService.listenForBoardRemoveRowEvent(), (event: IEvent) => {
    changeLayout((next) => {
      layoutService.removeRow(next, event.data.rowIndex);
    });
  });

  useEventEffect(eventService.listenForBoardMoveRowEvent(), (event: IEvent) => {
    changeLayout((next) => {
      layoutService.moveRow(next, event.data.previousIndex, event.data.currentIndex);
    });
  });

  useEventEffect(eventService.listenForLibraryAddGadgetEvents().pipe(throttleTime(1000)), (event: IEvent) => {
    if (!boardData) return;
    boardService.saveNewGadgetToBoard(boardData, event.data as IGadget);
    displayLastSelectedBoard();
  });

  useEventEffect(eventService.listenForBoardUpdateNameDescriptionRequestEvent(), (event: IEvent) => {
    boardOnScreen.change((next) => {
      if (next.id !== event.data['id']) return;
      Object.assign(next, { description: event.data['description'], title: event.data['title'], icon: event.data['icon'] });
    });
  });

  useEventEffect(eventService.listenForGadgetMoveRequestEvent(), (event: IEvent) => {
    changeLayout((next) => {
      moveGadget(next, event.data.instanceId, event.data.direction);
      boardService.updateBoardDueToDragAndDrop(next);
    });
  });

  function moveGadget(board: IBoard, instanceId: number, direction: 'left' | 'right' | 'up' | 'down') {
    const location = slotOf(board.rows, instanceId);
    if (!location) return;

    const { rowIndex, columnIndex, index } = location;
    const sourceColumn = board.rows[rowIndex].columns[columnIndex];

    let targetRowIndex = rowIndex;
    let targetColumnIndex = columnIndex;

    if (direction === 'left' || direction === 'right') {
      targetColumnIndex += direction === 'left' ? -1 : 1;
      const columnsInRow = board.rows[rowIndex].columns.length;
      if (targetColumnIndex < 0 || targetColumnIndex >= columnsInRow) return;
    } else {
      targetRowIndex += direction === 'up' ? -1 : 1;
      if (targetRowIndex < 0 || targetRowIndex >= board.rows.length) return;
      targetColumnIndex = Math.min(columnIndex, board.rows[targetRowIndex].columns.length - 1);
      if (targetColumnIndex < 0) return;
    }

    const targetColumn = board.rows[targetRowIndex].columns[targetColumnIndex];
    const [gadget] = sourceColumn.gadgets.splice(index, 1);
    targetColumn.gadgets.push(gadget);
  }

  const [drag, setDrag] = useState<GadgetDrag | null>(null);

  const [moveMessage, setMoveMessage] = useState('');
  const dragging = drag?.by === 'pointer';

  useEffect(() => {
    if (!dragging) return;
    document.body.classList.add('dragging-gadget');
    return () => document.body.classList.remove('dragging-gadget');
  }, [dragging]);

  // Nothing is left to move once the board may not change.
  useEffect(() => {
    if (locked) setDrag(null);
  }, [locked]);

  function pickUp(instanceId: number, by: GadgetDrag['by']): GadgetDrag | undefined {
    const slot = boardData && slotOf(boardData.rows, instanceId);
    const element = gadgetElement(instanceId);
    if (!slot || !element) return undefined;
    const box = { top: element.offsetTop, left: element.offsetLeft, width: element.offsetWidth, height: element.offsetHeight };
    const picked = { instanceId, box, slot, by };
    setDrag(picked);
    return picked;
  }

  /** Moves the gadget into its slot and saves the board; false when it did not move. */
  function drop({ instanceId, slot }: GadgetDrag): boolean {
    setDrag(null);
    let moved = false;
    if (boardService.isLocked()) return moved;
    boardOnScreen.change((next) => {
      moved = moveToSlot(next.rows, instanceId, slot);
      if (!moved) return;
      // It is in sight already, as the ghost or in its slot, so it should not fade in.
      animationService.skipNextEnter(instanceId);
      boardService.updateBoardDueToDragAndDrop(next);
    });
    return moved;
  }

  const moving = drag?.by === 'keyboard' ? drag : undefined;
  const gadgetMove: GadgetMove = {
    movingId: moving?.instanceId,
    instructionsId: 'gadget-move-instructions',
    toggle(instanceId, title) {
      if (moving) {
        const place = describeSlot(boardData!.rows, moving.instanceId, moving.slot);
        const moved = drop(moving);
        setMoveMessage(moved ? `Dropped in ${place}.` : 'Dropped where it was.');
        if (moved) focusMoveButton(moving.instanceId);
        return;
      }
      const picked = pickUp(instanceId, 'keyboard');
      if (picked) setMoveMessage(`Picked up ${title}, in ${describeSlot(boardData!.rows, instanceId, picked.slot)}.`);
    },
    onKeyDown(event: KeyboardEvent) {
      if (!moving) return;
      if (event.key === 'Escape') {
        event.preventDefault();
        gadgetMove.cancel();
        return;
      }
      const direction = moveDirectionOf(event.key);
      if (!direction) return;
      event.preventDefault();
      const slot = stepSlot(boardData!.rows, moving.instanceId, moving.slot, direction);
      if (sameSlot(slot, moving.slot)) return;
      setDrag({ ...moving, slot });
      setMoveMessage(`Now ${describeSlot(boardData!.rows, moving.instanceId, slot)}.`);
    },
    cancel() {
      if (!moving) return;
      setDrag(null);
      setMoveMessage('Move cancelled.');
    },
  };

  // The slot may be off screen when the keyboard moves it.
  useEffect(() => {
    if (moving) document.querySelector('[data-drop-target] .gadget-drop-slot')?.scrollIntoView({ block: 'nearest' });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [moving?.slot]);

  function handleDragStart({ active }: DragStartEvent) {
    pickUp(instanceIdOf(active.id), 'pointer');
  }

  /** Outside every column the last slot stays: what the board shows is where the gadget lands. */
  function handleDragMove({ collisions }: DragMoveEvent) {
    const slot = collisions?.[0]?.data?.slot as GadgetSlot | undefined;
    if (slot) setDrag((current) => (current && !sameSlot(current.slot, slot) ? { ...current, slot } : current));
  }

  function handleDragEnd() {
    if (drag) drop(drag);
  }

  const boardExists = boardData != null && boardData.id !== BoardType.EMPTYBOARDCOLLECTION;

  const selectedTabIndex = useMemo(() => {
    if (!boardData) return 0;
    const index = boardData.tabs?.findIndex((tab) => tab.id === boardData.id) ?? -1;
    return index >= 0 ? index : 0;
  }, [boardData]);

  function boardWidthClass() {
    return 'board-width-' + (boardData?.contentWidth || 'normal');
  }

  if (!boardExists) {
    return (
      <div className="empty-state">
        <MatIcon className="empty-state-icon">space_dashboard</MatIcon>
        <h2>Let's build your first dashboard</h2>
        <p>Here's a quick walkthrough of the two steps to get started.</p>

        <div className="tour">
          <div className="tour-frame">
            <div className="tour-stage">
              <div className="tour-toolbar-window">
                <img src={isDark ? '/assets/images/onboarding/toolbar-nav-dark.png' : '/assets/images/onboarding/toolbar-nav.png'} alt="" />
                <div className="tour-ring tour-ring-settings" />
              </div>
            </div>
            <div className="tour-stage">
              <img
                className="panel-image"
                src={isDark ? '/assets/images/onboarding/configuration-panel-dark.png' : '/assets/images/onboarding/configuration-panel.png'}
                alt="The board configuration panel, where a new board is defined"
              />
            </div>
            <div className="tour-stage">
              <div className="tour-toolbar-window">
                <img src={isDark ? '/assets/images/onboarding/board-bar-dark.png' : '/assets/images/onboarding/board-bar.png'} alt="" />
                <div className="tour-ring tour-ring-library" />
              </div>
            </div>
            <div className="tour-stage">
              <img
                className="panel-image"
                src={isDark ? '/assets/images/onboarding/library-panel-dark.png' : '/assets/images/onboarding/library-panel.png'}
                alt="The gadget library panel, listing gadgets that can be added to a board"
              />
            </div>
          </div>

          <div className="tour-dots" aria-hidden="true">
            <span className="tour-dot" />
            <span className="tour-dot" />
            <span className="tour-dot" />
            <span className="tour-dot" />
          </div>

          <div className="tour-caption">
            <p className="tour-caption-text">
              <strong>Step 1</strong>: select Settings, at the top, to create your first board.
            </p>
            <p className="tour-caption-text">
              <strong>Step 2</strong>: select Add gadget, beside the board's title, and choose one or more gadgets.
            </p>
          </div>
        </div>
      </div>
    );
  }

  return (
    <>
      {boardData!.tabs.length > 1 && (
        <Tabs
          value={selectedTabIndex}
          onChange={(_event, value) => displayNavSelectedBoard(boardData!.tabs[value].id)}
          className="board-tabs"
        >
          {boardData!.tabs.map((tab) => (
            <Tab key={tab.id} label={tab.title} />
          ))}
        </Tabs>
      )}

      <GadgetMoveContext.Provider value={locked ? null : gadgetMove}>
        <DndContext
          sensors={sensors}
          collisionDetection={slotUnderPointer}
          onDragStart={handleDragStart}
          onDragMove={handleDragMove}
          onDragEnd={handleDragEnd}
          onDragCancel={() => setDrag(null)}
        >
          <div className={`board-grid ${boardWidthClass()}`}>
            {boardData!.rows.map((row, rowIndex) => {
              const spans = columnSpans(layoutService.structureForRow(boardData!, rowIndex), row.columns.length);
              return (
                <div key={rowIndex} className="board-row">
                  {row.columns.map((column, columnIndex) => (
                    <BoardColumn
                      key={columnDropId(rowIndex, columnIndex)}
                      id={columnDropId(rowIndex, columnIndex)}
                      rowIndex={rowIndex}
                      columnIndex={columnIndex}
                      span={spans[columnIndex]}
                      gadgets={column.gadgets}
                      drag={drag}
                      disabled={locked}
                    />
                  ))}
                </div>
              );
            })}
          </div>
          <DragOverlay dropAnimation={animationService.prefersReducedMotion ? null : undefined}>
            {dragging && <GadgetGhost instanceId={drag.instanceId} />}
          </DragOverlay>
        </DndContext>
      </GadgetMoveContext.Provider>
      <p id={gadgetMove.instructionsId} hidden>
        {MOVE_INSTRUCTIONS}
      </p>
      <p className="gadget-move-message" role="status" data-testid="gadget-move-message">
        {moveMessage}
      </p>
    </>
  );
}
