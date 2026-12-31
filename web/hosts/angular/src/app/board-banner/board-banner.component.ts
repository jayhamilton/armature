import { Component, OnInit, ChangeDetectionStrategy } from '@angular/core';
import { AsyncPipe } from '@angular/common';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIcon } from '@angular/material/icon';
import { MatMenu, MatMenuItem, MatMenuTrigger } from '@angular/material/menu';
import { MatTooltip } from '@angular/material/tooltip';
import { boardCommands, boardIllustration, boardStateName, NO_ILLUSTRATION, type BoardCommand } from '@armature/core';
import { IllustrationMenuComponent } from '../shared/illustrations/illustration-menu/illustration-menu.component';
import { illustrationSrc } from '../shared/illustrations/illustration-options';
import { RbacDirective } from '../_authorization/rbac.directive';
import { ConfirmDialogComponent } from '../shared/confirm-dialog/confirm-dialog.component';
import { ShareDialogComponent, type ShareDialogData } from './share-dialog.component';
import { BoardEditingService } from '../board/board-editing.service';
import { BoardService } from '../board/board.service';
import { IBoard } from '../board/board.model';
import { EventService } from '../eventservice/event.service';

/**
 * The board's name and, beside it, what the person may do with it, from its links (INC-02c2, INC-11c):
 * add to it, lay it out, its next step, and a menu with the rest.
 */
@Component({
    selector: 'app-board-banner',
    templateUrl: './board-banner.component.html',
    styleUrls: ['./board-banner.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [AsyncPipe, MatButton, MatIcon, MatIconButton, MatMenu, MatMenuItem, MatMenuTrigger, MatTooltip, RbacDirective, IllustrationMenuComponent]
})
export class BoardBannerComponent implements OnInit {
  /** Today as a report's dateline writes it, in the person's own language; shown by the Report theme (SPEC-INC-21, 21c). */
  readonly today = new Date().toLocaleDateString(undefined, { weekday: 'long', month: 'long', day: 'numeric', year: 'numeric' });
  boardTitle: string = '';
  boardDescription: string = '';
  /** The picture beside the heading (SPEC-INC-21, 21d): the one chosen for the board, or the one picked for it. */
  picture: string | undefined;
  readonly illustrationSrc = illustrationSrc;
  readonly noPicture = NO_ILLUSTRATION;
  private currentBoard?: IBoard;
  private currentBoardId?: number;

  readonly editing$ = this.boardEditing.view$;
  readonly commands = boardCommands;
  readonly stateName = boardStateName;

  constructor(
    private boardService: BoardService,
    private eventService: EventService,
    private boardEditing: BoardEditingService,
    private dialog: MatDialog
  ) {
    this.setupEventHandlers();
  }

  ngOnInit(): void {
    this.boardService.getLastSelectedBoard().subscribe((board: IBoard) => {
      if (board?.title) this.applyBoard(board);
    });
  }

  openLibrary() {
    this.eventService.emitLibraryMenuOpenEvent();
  }

  openLayout() {
    this.eventService.emitBoardSideLayoutClickEvent();
  }

  choose(command: BoardCommand) {
    if (!command.confirm) {
      this.run(command);
      return;
    }
    const boardId = this.currentBoardId;
    this.dialog
      .open(ConfirmDialogComponent, { width: '380px', data: command.confirm(this.boardTitle) })
      .afterClosed()
      .subscribe((confirmed) => {
        // The answer is about the board asked about, not one that took its place meanwhile.
        if (confirmed && boardId === this.currentBoardId) this.run(command);
      });
  }

  private run({ name }: BoardCommand) {
    if (name === 'share') this.openSharing();
    else if (name === 'pause' || name === 'resume') this.boardService.togglePaused();
    else this.boardEditing.fire(name);
  }

  private openSharing() {
    if (this.currentBoardId === undefined) return;
    const data: ShareDialogData = { boardId: this.currentBoardId, boardTitle: this.boardTitle };
    this.dialog.open(ShareDialogComponent, { width: '560px', maxWidth: '95vw', data });
  }

  private setupEventHandlers() {
    this.eventService.listenForBoardSelectedEvent().subscribe((event) => {
      this.boardService.getBoardById(event.data).subscribe((board: IBoard) => {
        if (board?.title) this.applyBoard(board);
      });
    });

    // A newly created board becomes the last selected board, but that
    // happens after ngOnInit's initial (empty) read — without this the
    // banner stays blank until some other event (select/update/delete)
    // happens to fire.
    this.eventService.listenForBoardCreatedCompleteEvent().subscribe(() => {
      this.boardService.getLastSelectedBoard().subscribe((board: IBoard) => {
        if (board?.title) this.applyBoard(board);
      });
    });

    // Keep the banner in sync when the currently displayed board's
    // name/description/icon is edited from the Configure Boards dialog,
    // without waiting for it to be reselected.
    this.eventService
      .listenForBoardUpdateNameDescriptionRequestEvent()
      .subscribe((event) => {
        if (event.data['id'] === this.currentBoardId) {
          this.boardTitle = event.data['title'];
          this.boardDescription = event.data['description'] || '';
        }
      });

    // A deleted board falls back to whichever board becomes current; so does a change from elsewhere.
    this.eventService.listenForBoardDeletedCompleteEvent().subscribe(() => this.showLastSelectedBoard());
    this.eventService.listenForBoardsChangedElsewhereEvent().subscribe(() => this.showLastSelectedBoard());
  }

  private showLastSelectedBoard() {
    this.boardService.getLastSelectedBoard().subscribe((board: IBoard) => {
      if (board?.title) {
        this.applyBoard(board);
      } else {
        this.clearBoard();
      }
    });
  }

  private applyBoard(board: IBoard) {
    this.currentBoardId = board.id;
    this.currentBoard = board;
    this.picture = boardIllustration(board);
    this.boardTitle = board.title;
    this.boardDescription = board.description || '';
  }

  /** Sets the picture beside the board's heading, a built in illustration or none, and shows it at once. */
  choosePicture(illustration: string) {
    const board = this.currentBoard;
    if (!board) return;
    this.currentBoard = { ...board, illustration };
    this.picture = boardIllustration(this.currentBoard);
    this.boardService.setBoardIllustration(board.id, illustration).subscribe();
  }

  private clearBoard() {
    this.currentBoardId = undefined;
    this.currentBoard = undefined;
    this.picture = undefined;
    this.boardTitle = '';
    this.boardDescription = '';
  }
}
