import { Component, OnInit, ChangeDetectionStrategy, ChangeDetectorRef } from '@angular/core';
import { CdkDragDrop, moveItemInArray, transferArrayItem, CdkDropListGroup, CdkDropList } from '@angular/cdk/drag-drop';

import { IEvent, EventService } from '../eventservice/event.service';
import { BoardType, IBoard } from './board.model';
import { BoardService } from './board.service';
import { columnSpans, MOVE_INSTRUCTIONS, moveToSlot, whatChanged, type GadgetSlot } from '@armature/core';
import { BoardEditingService } from './board-editing.service';
import { GadgetMoveService } from './gadget-move.service';
import { animate, style, transition, trigger } from '@angular/animations';
import { IGadget } from '../gadgets/common/gadget-common/gadget-base/gadget.model';
import { UntypedFormControl } from '@angular/forms';
import { LayoutService } from '../layout/layout.service';
import { throttleTime } from 'rxjs/operators';
import { MatTabGroup, MatTab } from '@angular/material/tabs';
import { NgClass, AsyncPipe } from '@angular/common';
import { GadgetGridCellHostComponent } from '../gadgets/gadget-grid-cell-host/gadget-grid-cell-host.component';
import { MatIcon } from '@angular/material/icon';
import { AnimationService } from '../animation/animation.service';
import { ThemeService } from '../theme/theme.service';

@Component({
    selector: 'app-board',
    templateUrl: './board.component.html',
    styleUrls: ['./board.component.scss'],
    animations: [
        trigger('showHide', [
            transition(':enter', [
                style({ opacity: 0 }),
                animate('500ms', style({ opacity: 1 })),
            ]),
            transition(':leave', [
                style({ opacity: 1 }),
                animate('500ms', style({ opacity: 0 })),
            ]),
        ]),
    ],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [MatTabGroup, MatTab, CdkDropListGroup, NgClass, CdkDropList, GadgetGridCellHostComponent, MatIcon, AsyncPipe]
})
export class BoardComponent implements OnInit {
  boardData!: IBoard;
  boardExists: boolean;
  boardHasGadgets: boolean;
  locked = false;

  constructor(
    private eventService: EventService,
    private boardService: BoardService,
    private layoutService: LayoutService,
    private animationService: AnimationService,
    private changeDetectorRef: ChangeDetectorRef,
    public themeService: ThemeService,
    private boardEditing: BoardEditingService,
    readonly gadgetMove: GadgetMoveService
  ) {
    this.gadgetMove.connect({
      rows: () => this.boardData.rows,
      move: (instanceId, slot) => this.moveGadgetToSlot(instanceId, slot),
    });
    this.boardExists = false;
    this.boardHasGadgets = false;
    this.setupBoardEventListeners();

    // Disabling a cdkDropList also disables dragging for the cdkDrag items
    // inside it, so this one flag is enough to freeze every gadget on the
    // board without touching each gadget component individually.
    this.boardService.locked$.subscribe((locked) => {
      this.locked = locked;
      // Nothing is left to move once the board may not change.
      if (locked) this.gadgetMove.cancel();
      this.scheduleDetectChanges();
    });
  }

  selected = new UntypedFormControl(0);
  tabtitle: string = '';

  setSelected(val: number) {
    if (val < 0) {
      return;
    }
    this.displayNavSelectedBoard(this.boardData.tabs[val].id);
  }

  ngOnInit(): void {
    this.displayLastSelectedBoard();
  }

  /**
   * Event Listners
   */
  setupBoardEventListeners() {
    this.eventService
      .listenForBoardCreatedCompleteEvent()
      .subscribe((event: IEvent) => {
        this.displayLastSelectedBoard();
      });

    this.eventService
      .listenForBoardDeletedCompleteEvent()
      .subscribe((event: IEvent) => {
        this.displayLastSelectedBoard();
      });

    this.eventService.listenForBoardsChangedElsewhereEvent().subscribe(() => this.showWhatChanged());

    this.eventService
      .listenForBoardSelectedEvent()
      .subscribe((event: IEvent) => {
        this.displayNavSelectedBoard(event.data); //boardId
      });

      this.eventService
      .listenForLayoutChangeEvent()
      .subscribe((event: IEvent) => {
        this.applyLayoutChange(() =>
          this.layoutService.changeLayout(event, this.boardData)
        );
      });

    this.eventService
      .listenForBoardWidthChangeEvent()
      .subscribe((event: IEvent) => {
        this.applyLayoutChange(() =>
          this.layoutService.updateBoardWidth(this.boardData, event.data.contentWidth)
        );
      });

    this.eventService.listenForBoardAddRowEvent().subscribe(() => {
      this.applyLayoutChange(() => this.layoutService.addRow(this.boardData));
    });

    this.eventService.listenForBoardRemoveRowEvent().subscribe((event: IEvent) => {
      this.applyLayoutChange(() =>
        this.layoutService.removeRow(this.boardData, event.data.rowIndex)
      );
    });

    this.eventService.listenForBoardMoveRowEvent().subscribe((event: IEvent) => {
      this.applyLayoutChange(() =>
        this.layoutService.moveRow(
          this.boardData,
          event.data.previousIndex,
          event.data.currentIndex
        )
      );
    });

    this.eventService
      .listenForLibraryAddGadgetEvents()
      .pipe(throttleTime(1000))
      .subscribe((event: IEvent) => {
        this.saveNewGadget(event.data);
      });

      this.eventService.listenForGadgetPropertyChangeEvents()
      .subscribe((event:IEvent)=>{
        this.displayLastSelectedBoard();
      });

    this.eventService.listenForGadgetDeleteEvent().subscribe((event) => {
      this.displayLastSelectedBoard();
    });

    this.eventService.listenForGadgetMoveRequestEvent().subscribe((event: IEvent) => {
      this.moveGadget(event.data.instanceId, event.data.direction);
    });

    this.eventService.listenForBoardUpdateNameDescriptionRequestEvent().subscribe((event)=>{

      if (this.boardData.id === event.data['id']){
        this.boardData.description = event.data['description'];
        this.boardData.title = event.data['title'];
        this.boardData.icon = event.data['icon'];
        this.scheduleDetectChanges();
      }
    });
  }

  /**
   * Display last selected board
   * after the browser is launched or
   * if a new board is created. When a new board is created
   * that new board becomes the last selected board.
   */
  displayLastSelectedBoard() {
    //getBoardData
    this.boardService.getLastSelectedBoard().subscribe((boardData: IBoard) => {
      this.prepareBoardAndShow(boardData);

    });
  }

  /**
   * Display board based on navigation menu selection event
   */
  displayNavSelectedBoard(boardId: number) {
    //getBoardData
    this.boardService.getBoardById(boardId).subscribe((boardData: IBoard) => {
      this.prepareBoardAndShow(boardData);
    });
  }
  /**
   * Rudimentary board state management. this.boardData and this.boardExists
   * will determine what instructions/actions to display on the board.
   * @param boardData
   */
  prepareBoardAndShow(boardData: IBoard) {
    // What the board on screen offers comes from its links (INC-02c2).
    if (boardData?.id !== undefined && boardData.id !== BoardType.EMPTYBOARDCOLLECTION && boardData.id !== this.boardData?.id) {
      void this.boardEditing.show(boardData.id);
    }
    this.boardData = boardData;
    this.boardExists = this.doesABoardExist();
    this.scheduleDetectChanges();
    this.announceRowsChanged();
  }

  private detectChangesScheduled = false;

  /**
   * Draws the board as soon as the current cascade of events has settled,
   * without waiting for the app wide redraw the event service asks for.
   *
   * Calling detectChanges() synchronously here instead would check this view
   * before the rest of the tree has settled, which trips Angular's dev-mode
   * "changed after checked" verification, so it is deferred to a microtask.
   */
  private scheduleDetectChanges(): void {
    if (this.detectChangesScheduled) return;
    this.detectChangesScheduled = true;
    queueMicrotask(() => {
      this.detectChangesScheduled = false;
      this.changeDetectorRef.detectChanges();
    });
  }

  /**
   * Every row/layout mutation follows the same shape: record where the
   * gadgets are, change the board, re-render, then animate them from their
   * old positions to their new ones.
   *
   * detectChanges() in the middle is what makes the flip possible — the DOM
   * has to have actually moved before Flip can measure the new positions,
   * and the re-render would otherwise not happen until after this handler
   * returns.
   */
  private applyLayoutChange(mutate: () => void) {
    this.animationService.beginLayoutFlip();

    mutate();
    this.displayLastSelectedBoard();
    this.changeDetectorRef.detectChanges();

    this.animationService.completeLayoutFlip();
  }

  /**
   * Changed by the assistant, or someone else (INC-16d): its gadgets move to their places, and what is new is pointed
   * out. After the current cascade of events, like every other redraw.
   */
  private showWhatChanged() {
    this.boardService.getLastSelectedBoard().subscribe((board: IBoard) => {
      const { gadgets, places } = whatChanged(this.boardExists ? this.boardData : null, board);
      if (places) this.animationService.beginLayoutFlip();
      this.prepareBoardAndShow(board);
      if (!places && gadgets.length === 0) return;
      const count = board.rows.flatMap((row) => row.columns.flatMap((column) => column.gadgets)).length;
      // After the redraw that prepareBoardAndShow has put in the same queue.
      queueMicrotask(() => this.animationService.completeLayoutFlip(count, gadgets));
    });
  }

  /**
   * The layout panel lists the rows and counts their gadgets from the board
   * service, so tell it to read again whenever the board on screen changes:
   * a row, a layout, or a gadget added, moved, or removed (INC-11a).
   */
  private announceRowsChanged() {
    this.eventService.emitBoardRowsChangedEvent({
      data: { boardId: this.boardData?.id },
    });
  }

  saveNewGadget(gadgetData: IGadget) {
    this.boardService.saveNewGadgetToBoard(this.boardData, gadgetData);
    this.displayLastSelectedBoard();
  }

  doesABoardExist() {
    return this.boardData.id != BoardType.EMPTYBOARDCOLLECTION; //TODO - Refactor this state. Move the state/condition from board to BoardCollection.
  }

  doesTheBoardHaveGadgets() {
    let gadgetCount = 0;
    this.boardData.rows.forEach((rowData) => {
      rowData.columns.forEach((columnData) => {
        gadgetCount += columnData.gadgets.length;
      });
    });

    return gadgetCount > 0;
  }
  openLibrary() {
    this.eventService.emitLibraryMenuOpenEvent();
  }

  /** Unique per row+column — column index alone repeats across rows. */
  getColumnDropListId(rowIndex: number, columnIndex: number) {
    return 'r' + rowIndex + '-c' + columnIndex;
  }

  structureForRow(rowIndex: number) {
    return this.layoutService.structureForRow(this.boardData, rowIndex);
  }

  boardWidthClass() {
    return 'board-width-' + (this.boardData.contentWidth || 'normal');
  }

  /** Where each of a row's columns lies on the board's grid of twelve. */
  spansOf(rowIndex: number) {
    return columnSpans(this.structureForRow(rowIndex), this.boardData.rows[rowIndex]?.columns.length ?? 0);
  }

  readonly moveInstructions = MOVE_INSTRUCTIONS;

  /** The keyboard would drop the gadget in this column (INC-12b). */
  isMoveTarget(rowIndex: number, columnIndex: number): boolean {
    const slot = this.gadgetMove.moving()?.slot;
    return slot?.rowIndex === rowIndex && slot.columnIndex === columnIndex;
  }

  /**
   * Before which gadget of this column the keyboard's slot is drawn, or -1. The slot is counted without the moved
   * gadget, which is still drawn; where that gadget is already, no slot is needed.
   */
  moveSlotAt(rowIndex: number, columnIndex: number): number {
    const moving = this.gadgetMove.moving();
    if (!moving || !this.isMoveTarget(rowIndex, columnIndex)) return -1;
    const { index } = moving.slot;
    const own = this.boardData.rows[rowIndex].columns[columnIndex].gadgets.findIndex((g) => g.instanceId === moving.instanceId);
    if (own === index) return -1;
    return own !== -1 && own < index ? index + 1 : index;
  }

  private moveGadgetToSlot(instanceId: number, slot: GadgetSlot): boolean {
    if (this.locked || !moveToSlot(this.boardData.rows, instanceId, slot)) return false;
    this.animationService.skipNextEnter(instanceId);
    this.boardService.updateBoardDueToDragAndDrop(this.boardData);
    this.announceRowsChanged();
    this.scheduleDetectChanges();
    return true;
  }

  drop(event: CdkDragDrop<IGadget[]>) {
    if (this.gadgetMove.takeDragCancelled()) return;
    this.animationService.skipNextEnter(event.previousContainer.data[event.previousIndex].instanceId);
    if (event.previousContainer === event.container) {
      moveItemInArray(
        event.container.data,
        event.previousIndex,
        event.currentIndex
      );
    } else {
      transferArrayItem(
        event.previousContainer.data,
        event.container.data,
        event.previousIndex,
        event.currentIndex
      );
    }

    this.boardService.updateBoardDueToDragAndDrop(this.boardData);
    this.announceRowsChanged();
  }

  /**
   * Chat-driven equivalent of drop() above — same persistence call, but
   * triggered from EventService (cross-component) instead of a drag
   * gesture in this component's own template, so the view needs an
   * explicit refresh via scheduleDetectChanges() afterward.
   */
  private moveGadget(instanceId: number, direction: 'left' | 'right' | 'up' | 'down') {
    const location = this.findGadgetLocation(instanceId);
    if (!location) return;

    const { rowIndex, columnIndex, gadgetIndex } = location;
    const sourceColumn = this.boardData.rows[rowIndex].columns[columnIndex];

    let targetRowIndex = rowIndex;
    let targetColumnIndex = columnIndex;

    if (direction === 'left' || direction === 'right') {
      targetColumnIndex += direction === 'left' ? -1 : 1;
      const columnsInRow = this.boardData.rows[rowIndex].columns.length;
      if (targetColumnIndex < 0 || targetColumnIndex >= columnsInRow) return;
    } else {
      targetRowIndex += direction === 'up' ? -1 : 1;
      if (targetRowIndex < 0 || targetRowIndex >= this.boardData.rows.length) return;
      // A different row may have a different column count — land on the
      // nearest valid column rather than refusing the move.
      targetColumnIndex = Math.min(columnIndex, this.boardData.rows[targetRowIndex].columns.length - 1);
      if (targetColumnIndex < 0) return;
    }

    const targetColumn = this.boardData.rows[targetRowIndex].columns[targetColumnIndex];
    const [gadget] = sourceColumn.gadgets.splice(gadgetIndex, 1);
    targetColumn.gadgets.push(gadget);

    this.boardService.updateBoardDueToDragAndDrop(this.boardData);
    this.announceRowsChanged();
    this.scheduleDetectChanges();
  }

  private findGadgetLocation(
    instanceId: number
  ): { rowIndex: number; columnIndex: number; gadgetIndex: number } | undefined {
    for (let rowIndex = 0; rowIndex < this.boardData.rows.length; rowIndex++) {
      const columns = this.boardData.rows[rowIndex].columns;
      for (let columnIndex = 0; columnIndex < columns.length; columnIndex++) {
        const gadgetIndex = columns[columnIndex].gadgets.findIndex((g) => g.instanceId === instanceId);
        if (gadgetIndex !== -1) return { rowIndex, columnIndex, gadgetIndex };
      }
    }
    return undefined;
  }
}
