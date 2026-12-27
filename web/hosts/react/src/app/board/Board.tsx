import { useEffect, useMemo, useState } from 'react';
import {
  DndContext,
  DragOverlay,
  type DragMoveEvent,
  type DragStartEvent,
  PointerSensor,
  useSensor,
  useSensors,
} from '@dnd-kit/core';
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
import {
  type DropSlot,
  findGadgetLocation,
  type GadgetDrag,
  gadgetElement,
  instanceIdOf,
  moveToSlot,
  sameSlot,
  slotUnderPointer,
} from './gadget-drag';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import { BoardType, type IBoard, type IRow } from './board.model';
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
  useEventEffect(eventService.listenForBoardsChangedElsewhereEvent(), () => displayLastSelectedBoard());
  useEventEffect(eventService.listenForBoardSelectedEvent(), (event: IEvent) =>
    displayNavSelectedBoard(event.data)
  );
  useEventEffect(eventService.listenForGadgetPropertyChangeEvents(), () => displayLastSelectedBoard());
  useEventEffect(eventService.listenForGadgetDeleteEvent(), () => displayLastSelectedBoard());

  useEventEffect(eventService.listenForLayoutChangeEvent(), (event: IEvent) => {
    boardOnScreen.change((next) => {
      layoutService.changeLayout(event, next);
    });
  });

  useEventEffect(eventService.listenForBoardWidthChangeEvent(), (event: IEvent) => {
    boardOnScreen.change((next) => {
      layoutService.updateBoardWidth(next, event.data.contentWidth);
    });
  });

  useEventEffect(eventService.listenForRowWidthChangeEvent(), (event: IEvent) => {
    boardOnScreen.change((next) => {
      layoutService.updateRowWidth(next, event.data.rowIndex, event.data.contentWidth);
    });
  });

  useEventEffect(eventService.listenForBoardAddRowEvent(), () => {
    boardOnScreen.change((next) => {
      layoutService.addRow(next);
    });
  });

  useEventEffect(eventService.listenForBoardRemoveRowEvent(), (event: IEvent) => {
    boardOnScreen.change((next) => {
      layoutService.removeRow(next, event.data.rowIndex);
    });
  });

  useEventEffect(eventService.listenForBoardMoveRowEvent(), (event: IEvent) => {
    boardOnScreen.change((next) => {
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
    boardOnScreen.change((next) => {
      moveGadget(next, event.data.instanceId, event.data.direction);
      boardService.updateBoardDueToDragAndDrop(next);
    });
  });

  function moveGadget(board: IBoard, instanceId: number, direction: 'left' | 'right' | 'up' | 'down') {
    const location = findGadgetLocation(board, instanceId);
    if (!location) return;

    const { rowIndex, columnIndex, gadgetIndex } = location;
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
    const [gadget] = sourceColumn.gadgets.splice(gadgetIndex, 1);
    targetColumn.gadgets.push(gadget);
  }

  const [drag, setDrag] = useState<GadgetDrag | null>(null);

  useEffect(() => {
    if (!drag) return;
    document.body.classList.add('dragging-gadget');
    return () => document.body.classList.remove('dragging-gadget');
  }, [drag !== null]); // eslint-disable-line react-hooks/exhaustive-deps

  function handleDragStart({ active }: DragStartEvent) {
    const instanceId = instanceIdOf(active.id);
    const from = boardData && findGadgetLocation(boardData, instanceId);
    const element = gadgetElement(instanceId);
    if (!from || !element) return;
    setDrag({
      instanceId,
      box: { top: element.offsetTop, left: element.offsetLeft, width: element.offsetWidth, height: element.offsetHeight },
      slot: { rowIndex: from.rowIndex, columnIndex: from.columnIndex, index: from.gadgetIndex },
    });
  }

  /** Outside every column the last slot stays: what the board shows is where the gadget lands. */
  function handleDragMove({ collisions }: DragMoveEvent) {
    const slot = collisions?.[0]?.data?.slot as DropSlot | undefined;
    if (slot) setDrag((current) => (current && !sameSlot(current.slot, slot) ? { ...current, slot } : current));
  }

  function handleDragEnd() {
    setDrag(null);
    if (!drag || boardService.isLocked()) return;
    boardOnScreen.change((next) => {
      if (!moveToSlot(next, drag.instanceId, drag.slot)) return;
      // The ghost already glides into place; the gadget should not fade in under it.
      animationService.skipNextEnter(drag.instanceId);
      boardService.updateBoardDueToDragAndDrop(next);
    });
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

  /** A row's own width wins over the board's, whose class wraps every row (INC-11b). */
  function rowWidthClass(row: IRow) {
    return row.contentWidth ? 'board-width-' + row.contentWidth : '';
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

      <DndContext
        sensors={sensors}
        collisionDetection={slotUnderPointer}
        onDragStart={handleDragStart}
        onDragMove={handleDragMove}
        onDragEnd={handleDragEnd}
        onDragCancel={() => setDrag(null)}
      >
        <div className={boardWidthClass()}>
          {boardData!.rows.map((row, rowIndex) => (
            <div key={rowIndex} className={['board-row', layoutService.structureForRow(boardData!, rowIndex), rowWidthClass(row)].filter(Boolean).join(' ')}>
              {row.columns.map((column, columnIndex) => (
                <BoardColumn
                  key={columnDropId(rowIndex, columnIndex)}
                  id={columnDropId(rowIndex, columnIndex)}
                  rowIndex={rowIndex}
                  columnIndex={columnIndex}
                  gadgets={column.gadgets}
                  drag={drag}
                  disabled={locked}
                />
              ))}
            </div>
          ))}
        </div>
        <DragOverlay dropAnimation={animationService.prefersReducedMotion ? null : undefined}>
          {drag && <GadgetGhost instanceId={drag.instanceId} />}
        </DragOverlay>
      </DndContext>
    </>
  );
}
