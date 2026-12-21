import { ChangeDetectionStrategy, ChangeDetectorRef, Component, Input, OnChanges, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import {
  compositionActions,
  describeChange,
  presentProblem,
  ProblemError,
  type BoardCompositionResource,
  type CompositionAction,
} from '@armature/core';
import { SyncController } from '../board/sync-controller.service';

// Labels match the React host's card, so one conformance test reads both hosts.
const ACTION_LABELS: Record<CompositionAction, string> = { apply: 'Apply', reject: 'Reject', undo: 'Undo' };
const STATE_LABELS: Record<BoardCompositionResource['state'], string> = {
  PROPOSED: 'Proposed',
  APPLIED: 'Applied',
  REJECTED: 'Rejected',
  UNDONE: 'Undone',
};

/**
 * A board the assistant proposed (SPEC-INC-03, 03e): the diff in plain words, and one button for each
 * transition the composition's links offer, the same card as the React host's. Nothing changes on a
 * board until the person presses Apply; Undo puts it back as a new change.
 */
@Component({
  selector: 'app-board-composition-card',
  standalone: true,
  imports: [MatButtonModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="agent-panel__component-card" data-testid="board-composition">
      <div class="agent-panel__component-label">{{ composition?.newBoard ? 'Proposed new board' : 'Proposed board changes' }}</div>
      @if (!composition && !failure) {
        <p>Loading the proposal…</p>
      }
      @if (composition; as current) {
        <div class="agent-panel__composition-title">
          <span class="agent-panel__gadget-title">{{ current.proposal.title }}</span>
          <span class="agent-panel__applied-badge">{{ stateLabel(current) }}</span>
        </div>
        <ul class="agent-panel__composition-changes">
          @for (line of changes(current); track $index) {
            <li>{{ line }}</li>
          }
        </ul>
        <div class="agent-panel__composition-actions">
          @for (action of actions(current); track action) {
            @if (action === 'apply') {
              <button mat-flat-button [disabled]="working" [attr.title]="linkTitle(current, action)" (click)="take(action)">
                {{ label(action) }}
              </button>
            } @else {
              <button mat-stroked-button [disabled]="working" [attr.title]="linkTitle(current, action)" (click)="take(action)">
                {{ label(action) }}
              </button>
            }
          }
        </div>
      }
      @if (failure) {
        <p class="agent-panel__composition-failure" role="alert">{{ failure }}</p>
      }
    </div>
  `,
  styles: [
    `.agent-panel__composition-title { display: flex; align-items: baseline; justify-content: space-between; gap: 8px; }`,
    `.agent-panel__composition-changes { margin: 8px 0; padding-left: 20px; }`,
    `.agent-panel__composition-actions { display: flex; gap: 8px; flex-wrap: wrap; }`,
    `.agent-panel__composition-failure { color: var(--app-error, #f44336); margin-bottom: 0; }`,
  ],
})
export class BoardCompositionCardComponent implements OnChanges {
  /** The composition's link, from the `board-composition` ui part. */
  @Input() href?: string;

  composition?: BoardCompositionResource;
  failure?: string;
  working = false;

  private readonly syncController = inject(SyncController);
  private readonly cdr = inject(ChangeDetectorRef);

  ngOnChanges() {
    if (!this.href) return;
    this.syncController.sync
      .compositions()
      .load(this.href)
      .then((loaded) => (this.composition = loaded))
      .catch((error: unknown) => (this.failure = describeFailure(error)))
      .finally(() => this.cdr.markForCheck());
  }

  async take(action: CompositionAction) {
    if (!this.composition) return;
    this.working = true;
    this.failure = undefined;
    try {
      this.composition = await this.syncController.sync.compositions().take(this.composition, action);
      if (action !== 'reject') await this.syncController.sync.refresh();
    } catch (error) {
      this.failure = describeFailure(error);
    } finally {
      this.working = false;
      this.cdr.markForCheck();
    }
  }

  actions(composition: BoardCompositionResource): CompositionAction[] {
    return compositionActions(composition);
  }

  changes(composition: BoardCompositionResource): string[] {
    return composition.changes.map(describeChange);
  }

  label(action: CompositionAction): string {
    return ACTION_LABELS[action];
  }

  stateLabel(composition: BoardCompositionResource): string {
    return STATE_LABELS[composition.state];
  }

  linkTitle(composition: BoardCompositionResource, action: CompositionAction): string | null {
    return (composition._links?.[`arm:${action}`] as { title?: string } | undefined)?.title ?? null;
  }
}

function describeFailure(error: unknown): string {
  if (error instanceof ProblemError) {
    const presented = presentProblem(error.problem);
    return presented.detail ? `${presented.title}. ${presented.detail}` : presented.title;
  }
  return "Sorry, I couldn't reach the board proposal. Please try again.";
}
