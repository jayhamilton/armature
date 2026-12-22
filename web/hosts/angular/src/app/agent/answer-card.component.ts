import {
  ChangeDetectionStrategy,
  ChangeDetectorRef,
  Component,
  ElementRef,
  Input,
  OnChanges,
  ViewChild,
  inject,
} from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { defineGadgetElement } from '@armature/elements';
import {
  answerConfig,
  canPin,
  presentProblem,
  ProblemError,
  type AnswerResource,
  type PinnedAnswerResource,
} from '@armature/core';
import { BoardService } from '../board/board.service';
import { SyncController } from '../board/sync-controller.service';

// Labels match the React host's card, so one conformance test reads both hosts.
const STATE_LABELS: Record<PinnedAnswerResource['state'], string> = {
  FRESH: 'Up to date',
  STALE: 'Out of date',
  REFRESHING: 'Refreshing',
  FAILED: 'Refresh failed',
};

/** A gadget element: config and data are properties it draws from. */
type GadgetElementNode = HTMLElement & { config?: Record<string, unknown>; data?: unknown };

/**
 * An answer from the assistant (SPEC-INC-05, 05c): the answer's gadget drawn by its shared element from
 * the data the answer read, and Pin while the answer's links offer it, the same card as the React host's.
 * Pinning puts the gadget on the board on screen (or the backend's default board) and keeps it current.
 */
@Component({
  selector: 'app-answer-card',
  standalone: true,
  imports: [MatButtonModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="agent-panel__component-card" data-testid="answer">
      <div class="agent-panel__component-label">Answer</div>
      @if (!answer && !failure) {
        <p>Loading the answer…</p>
      }
      @if (answer; as current) {
        <div class="agent-panel__answer-title">
          <span class="agent-panel__gadget-title">{{ current.gadget.title }}</span>
          @if (pinned; as where) {
            <span class="agent-panel__applied-badge">{{ stateLabel(where) }}</span>
          }
        </div>
      }
      <div class="agent-panel__answer-gadget" #body></div>
      @if (pinned) {
        <p class="agent-panel__answer-pinned">Pinned to {{ boardTitle ?? 'a board' }}</p>
      }
      @if (answer && pinnable(answer)) {
        <div class="agent-panel__answer-actions">
          <button mat-flat-button [disabled]="working" (click)="pin()">Pin to board</button>
        </div>
      }
      @if (failure) {
        <p class="agent-panel__answer-failure" role="alert">{{ failure }}</p>
      }
    </div>
  `,
  styles: [
    `.agent-panel__answer-title { display: flex; align-items: baseline; justify-content: space-between; gap: 8px; }`,
    `.agent-panel__answer-gadget { margin: 8px 0; }`,
    `.agent-panel__answer-gadget:not(:empty) { height: 180px; }`,
    `.agent-panel__answer-pinned { margin: 4px 0; font-size: 0.85rem; }`,
    `.agent-panel__answer-actions { display: flex; gap: 8px; flex-wrap: wrap; }`,
    `.agent-panel__answer-failure { color: var(--app-error, #f44336); margin-bottom: 0; }`,
  ],
})
export class AnswerCardComponent implements OnChanges {
  /** The answer's link, from the `answer` ui part. */
  @Input() href?: string;

  @ViewChild('body', { static: true }) body!: ElementRef<HTMLElement>;

  answer?: AnswerResource;
  pinned?: PinnedAnswerResource;
  boardTitle?: string;
  failure?: string;
  working = false;

  private element?: GadgetElementNode;
  private readonly syncController = inject(SyncController);
  private readonly boardService = inject(BoardService);
  private readonly cdr = inject(ChangeDetectorRef);

  async ngOnChanges() {
    if (!this.href) return;
    try {
      const answers = this.syncController.sync.answers();
      this.answer = await answers.load(this.href);
      await this.mount(this.answer);
      const found = await answers.pinnedFrom(this.answer);
      if (found) await this.showPinned(found);
    } catch (error) {
      this.failure = describeFailure(error);
    } finally {
      this.cdr.markForCheck();
    }
  }

  async pin() {
    if (!this.answer) return;
    this.working = true;
    this.failure = undefined;
    try {
      const board = await firstValueFrom(this.boardService.getLastSelectedBoard()).catch(() => undefined);
      const boardId = board?.id === undefined ? undefined : await this.syncController.sync.boardIdOf(board.id);
      const made = await this.syncController.sync.answers().pin(this.answer, boardId);
      await this.syncController.sync.refresh();
      await this.showPinned(made);
      this.answer = await this.syncController.sync.answers().load(this.answer.href);
    } catch (error) {
      this.failure = describeFailure(error);
    } finally {
      this.working = false;
      this.cdr.markForCheck();
    }
  }

  pinnable(answer: AnswerResource): boolean {
    return canPin(answer);
  }

  stateLabel(pinned: PinnedAnswerResource): string {
    return STATE_LABELS[pinned.state];
  }

  private async showPinned(found: PinnedAnswerResource): Promise<void> {
    this.pinned = found;
    this.boardTitle = await this.syncController.sync.titleOf(found.board.id);
    this.render();
  }

  private async mount(answer: AnswerResource): Promise<void> {
    const tag = await defineGadgetElement(answer.gadget.type);
    if (!tag) return;
    this.element = document.createElement(tag) as GadgetElementNode;
    this.body.nativeElement.replaceChildren(this.element);
    this.render();
  }

  private render(): void {
    if (!this.element || !this.answer) return;
    this.element.config = answerConfig(this.answer);
    this.element.data = this.pinned?.value ?? this.answer.value;
  }
}

function describeFailure(error: unknown): string {
  if (error instanceof ProblemError) {
    const presented = presentProblem(error.problem);
    return presented.detail ? `${presented.title}. ${presented.detail}` : presented.title;
  }
  return "Sorry, I couldn't reach the answer. Please try again.";
}
