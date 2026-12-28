import {
  afterNextRender, afterRenderEffect, ChangeDetectionStrategy, Component, DestroyRef, ElementRef, inject, signal, viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatIconButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { MatMenu, MatMenuItem, MatMenuTrigger } from '@angular/material/menu';
import { MatTooltip } from '@angular/material/tooltip';
import { merge } from 'rxjs';
import { Hiearchy, type IBoard } from '../board/board.model';
import { BoardService } from '../board/board.service';
import { EventService } from '../eventservice/event.service';

/**
 * The boards, as tabs in the top bar (INC-16a): the one on screen is underlined. When they do not all fit, the tabs
 * scroll sideways and a menu lists every board. The same as the React host's BoardSwitcher.
 */
@Component({
  selector: 'app-board-switcher',
  templateUrl: './board-switcher.component.html',
  styleUrl: './board-switcher.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [MatIcon, MatIconButton, MatMenu, MatMenuItem, MatMenuTrigger, MatTooltip],
})
export class BoardSwitcherComponent {
  private readonly boardService = inject(BoardService);
  private readonly events = inject(EventService);
  private readonly tabs = viewChild<ElementRef<HTMLElement>>('tabs');

  readonly boards = signal<readonly IBoard[]>([]);
  readonly selected = signal<number | undefined>(undefined);
  readonly mark = signal<{ left: number; width: number } | undefined>(undefined, {
    equal: (a, b) => a?.left === b?.left && a?.width === b?.width,
  });
  readonly overflowing = signal(false);

  constructor() {
    this.load();
    merge(
      this.events.listenForBoardCreatedCompleteEvent(),
      this.events.listenForBoardDeletedCompleteEvent(),
      this.events.listenForBoardsChangedElsewhereEvent(),
      this.events.listenForBoardUpdateNameDescriptionRequestEvent(),
    ).pipe(takeUntilDestroyed()).subscribe(() => this.load());
    this.events.listenForBoardSelectedEvent().pipe(takeUntilDestroyed()).subscribe((event) => this.selected.set(event.data));

    // The tabs change width with the window, with the bar's other buttons, and once the font has loaded.
    let observer: ResizeObserver | undefined;
    afterNextRender(() => (observer = new ResizeObserver(() => this.measure())));
    afterRenderEffect(() => {
      this.boards();
      this.selected();
      this.overflowing();
      const strip = this.tabs()?.nativeElement;
      observer?.disconnect();
      if (!strip) return;
      observer?.observe(strip);
      for (const tab of strip.querySelectorAll('.board-switch')) observer?.observe(tab);
      this.measure();
      const current = strip.querySelector<HTMLElement>('[aria-current]');
      if (current) strip.scrollTo({ left: current.offsetLeft - Math.max(0, strip.clientWidth - current.offsetWidth) / 2 });
    });
    inject(DestroyRef).onDestroy(() => observer?.disconnect());
  }

  select(id: number): void {
    this.selected.set(id);
    this.events.emitBoardSelectedEvent({ data: id });
  }

  private load(): void {
    this.boardService.getBoardCollection().subscribe(({ boardList }) => {
      this.boards.set(boardList.filter((board) => board.relationship === Hiearchy.PARENT));
    });
    // The board on screen is always the last selected one, also after making or deleting a board.
    this.boardService.getLastSelectedBoard().subscribe((board) => {
      if (board?.id != null) this.selected.set(board.id);
    });
  }

  private measure(): void {
    const strip = this.tabs()?.nativeElement;
    if (!strip) return;
    const current = strip.querySelector<HTMLElement>('[aria-current]');
    this.mark.set(current ? { left: current.offsetLeft, width: current.offsetWidth } : undefined);
    this.overflowing.set(strip.scrollWidth > strip.clientWidth + 1);
  }
}
