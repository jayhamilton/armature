import { useMemo, useState } from 'react';
import {
  DndContext,
  type DragEndEvent,
  PointerSensor,
  useSensor,
  useSensors,
} from '@dnd-kit/core';
import { SortableContext, useSortable, verticalListSortingStrategy } from '@dnd-kit/sortable';
import { CSS } from '@dnd-kit/utilities';
import Button from '@mui/material/Button';
import IconButton from '@mui/material/IconButton';
import Tooltip from '@mui/material/Tooltip';
import { useObservableValue } from 'src/lib/useObservable';
import { boardOnScreen } from '../board/board-on-screen';
import { eventService } from '../eventservice/event.service';
import { layoutService, LayoutService } from './layout.service';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import { boardWidths, BoardWidth, layouts, type LayoutType } from './layout.model';
import type { IBoard } from '../board/board.model';
import './Layout.css';

interface IRowSummary {
  index: number;
  structure: string;
  columnCount: number;
  gadgetCount: number;
  /** The row's own width; undefined when it follows the board's. */
  contentWidth?: string;
}

function summarizeRows(board: IBoard): IRowSummary[] {
  const boardRows = board.rows || [];
  return boardRows.map((row, index) => {
    const structure = layoutService.structureForRow(board, index);
    return {
      index,
      structure,
      columnCount: row.columns?.length ?? LayoutService.columnCountFor(structure),
      gadgetCount: (row.columns || []).reduce(
        (total, column) => total + (column.gadgets?.length ?? 0),
        0
      ),
      contentWidth: row.contentWidth,
    };
  });
}

const widthLabel = (value?: string) => boardWidths.find((width) => width.value === value)?.label ?? '';
const rowDragId = (index: number) => `row-${index}`;
const rowIndexOf = (dragId: string | number) => Number(String(dragId).replace('row-', ''));

function RowItem({
  row,
  selected,
  canRemove,
  onSelect,
  onRemove,
}: {
  row: IRowSummary;
  selected: boolean;
  canRemove: boolean;
  onSelect: () => void;
  onRemove: (event: React.MouseEvent) => void;
}) {
  const { attributes, listeners, setNodeRef, transform, transition } = useSortable({
    id: rowDragId(row.index),
  });

  return (
    <li
      ref={setNodeRef}
      style={{ transform: CSS.Transform.toString(transform), transition }}
      className={['row-item', selected ? 'selected' : ''].filter(Boolean).join(' ')}
      onClick={onSelect}
    >
      <span {...attributes} {...listeners} aria-label="Drag to reorder row">
        <Tooltip title="Drag to reorder">
          <MatIcon className="row-item-handle">drag_indicator</MatIcon>
        </Tooltip>
      </span>
      <MatIcon className="row-item-icon">table_rows</MatIcon>
      <span className="row-item-label">Row {row.index + 1}</span>
      <span className="row-item-meta">
        {row.columnCount} {row.columnCount === 1 ? 'column' : 'columns'} &middot; {row.gadgetCount}{' '}
        {row.gadgetCount === 1 ? 'gadget' : 'gadgets'}
        {row.contentWidth && <> &middot; {widthLabel(row.contentWidth)}</>}
      </span>
      {canRemove && (
        <Tooltip
          title={row.gadgetCount > 0 ? 'Remove row (its gadgets move to Row 1)' : 'Remove row'}
        >
          <IconButton className="row-item-remove" size="small" onClick={onRemove} aria-label="Remove row">
            <MatIcon>delete</MatIcon>
          </IconButton>
        </Tooltip>
      )}
    </li>
  );
}

/** The three width presets, and for a row a first choice that follows the board. */
function WidthChoice({
  label,
  value,
  boardDefault,
  onChoose,
}: {
  label: string;
  value: string | undefined;
  /** The board's width, when choosing for a row. */
  boardDefault?: BoardWidth;
  onChoose: (width: BoardWidth | undefined) => void;
}) {
  return (
    <div className="width-choice" role="group" aria-label={label}>
      {boardDefault && (
        <Tooltip title={`Follows the board: ${widthLabel(boardDefault)}`} describeChild>
          <button type="button" aria-pressed={value === undefined} onClick={() => onChoose(undefined)}>
            Board default
          </button>
        </Tooltip>
      )}
      {boardWidths.map((width) => (
        <Tooltip key={width.value} title={width.description} describeChild>
          <button type="button" aria-pressed={value === width.value} onClick={() => onChoose(width.value)}>
            {width.label}
          </button>
        </Tooltip>
      ))}
    </div>
  );
}

/** Ported from armature-ui's SidelayoutComponent. */
export function Layout() {
  // The panel keeps no copy of the board, only which row is selected (INC-11a).
  const board = useObservableValue(boardOnScreen.board$, () => boardOnScreen.current());
  const rows = useMemo(() => (board ? summarizeRows(board) : []), [board]);
  const [selected, setSelected] = useState<{ boardId?: number; rowIndex: number }>({ rowIndex: 0 });
  const sensors = useSensors(useSensor(PointerSensor, { activationConstraint: { distance: 4 } }));

  // A choice made on another board does not carry over, and one past the end means the last row.
  const selectedRowIndex = selected.boardId === board?.id ? Math.min(selected.rowIndex, Math.max(0, rows.length - 1)) : 0;
  const selectedRow = rows[selectedRowIndex];
  const selectedWidth = (board?.contentWidth as BoardWidth) || BoardWidth.NORMAL;
  const canRemoveRow = rows.length > 1;

  function selectRow(rowIndex: number) {
    setSelected({ boardId: board?.id, rowIndex });
  }

  function addRow() {
    selectRow(rows.length);
    eventService.emitBoardAddRowEvent();
  }

  function indexAfterMove(index: number, from: number, to: number): number {
    if (index === from) return to;
    if (from < index && to >= index) return index - 1;
    if (from > index && to <= index) return index + 1;
    return index;
  }

  function handleDragEnd(event: DragEndEvent) {
    const { active, over } = event;
    if (!over || active.id === over.id) return;
    const previousIndex = rowIndexOf(active.id);
    const currentIndex = rowIndexOf(over.id);

    selectRow(indexAfterMove(selectedRowIndex, previousIndex, currentIndex));
    eventService.emitBoardMoveRowEvent({ data: { previousIndex, currentIndex } });
  }

  function removeRow(index: number, mouseEvent: React.MouseEvent) {
    mouseEvent.stopPropagation();
    if (!canRemoveRow) return;
    // Keep the same row selected when one above it goes.
    if (index < selectedRowIndex) selectRow(selectedRowIndex - 1);
    eventService.emitBoardRemoveRowEvent({ data: { rowIndex: index } });
  }

  function selectBoardLayout(structure: LayoutType) {
    eventService.emitLayoutChange({ data: { structure, rowIndex: selectedRowIndex } });
  }

  function selectBoardWidth(contentWidth: BoardWidth) {
    eventService.emitBoardWidthChangeEvent({ data: { contentWidth } });
  }

  function selectRowWidth(contentWidth: BoardWidth | undefined) {
    eventService.emitRowWidthChangeEvent({ data: { rowIndex: selectedRowIndex, contentWidth } });
  }

  function close() {
    eventService.emitBoardSideLayoutClickEvent();
  }

  return (
    <div className="layout-panel">
      <div className="layout-panel-header">
        <span className="layout-panel-title">Board Layouts</span>
        <IconButton className="layout-panel-close" onClick={close} aria-label="Close board layouts panel" size="small">
          <MatIcon>close</MatIcon>
        </IconButton>
      </div>

      <div className="layout-panel-body">
        <div className="width-section">
          <h3 className="section-label">Board width</h3>
          <WidthChoice label="Board width" value={selectedWidth} onChoose={(width) => width && selectBoardWidth(width)} />
        </div>

        <div className="row-section">
          <h3 className="section-label">Rows</h3>

          <DndContext sensors={sensors} onDragEnd={handleDragEnd}>
            <SortableContext items={rows.map((r) => rowDragId(r.index))} strategy={verticalListSortingStrategy}>
              <ul className="row-list">
                {rows.map((row) => (
                  <RowItem
                    key={row.index}
                    row={row}
                    selected={row.index === selectedRowIndex}
                    canRemove={canRemoveRow}
                    onSelect={() => selectRow(row.index)}
                    onRemove={(e) => removeRow(row.index, e)}
                  />
                ))}
              </ul>
            </SortableContext>
          </DndContext>

          <Button variant="outlined" color="primary" className="add-row-button" onClick={addRow} startIcon={<MatIcon>add</MatIcon>}>
            Add Row
          </Button>
        </div>

        {selectedRow && (
          <div className="layout-section">
            <h3 className="section-label">Row {selectedRowIndex + 1} columns</h3>
            <div className="layout-choice" role="group" aria-label={`Row ${selectedRowIndex + 1} columns`}>
              {layouts.map((layout) => (
                <Tooltip key={layout.id} title={layout.label}>
                  <button
                    type="button"
                    aria-label={layout.label}
                    aria-pressed={selectedRow.structure === layout.structure}
                    onClick={() => selectBoardLayout(layout.structure)}
                  >
                    <img src={`/assets/images/layout/${layout.structure}.png`} alt="" />
                  </button>
                </Tooltip>
              ))}
            </div>

            <h3 className="section-label">Row {selectedRowIndex + 1} width</h3>
            <WidthChoice
              label={`Row ${selectedRowIndex + 1} width`}
              value={selectedRow.contentWidth}
              boardDefault={selectedWidth}
              onChoose={selectRowWidth}
            />
          </div>
        )}
      </div>
    </div>
  );
}
