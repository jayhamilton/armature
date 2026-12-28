import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogActions, MatDialogContent, MatDialogRef, MatDialogTitle } from '@angular/material/dialog';
import { MatIcon } from '@angular/material/icon';
import { explainProblemPrompt, presentProblem, type Problem, type ProblemAction } from '@armature/core';
import { EventService } from '../../eventservice/event.service';

/** What the dialog shows: the problem, what it is about, and the host's own remedies. */
export interface ErrorPresenterData {
  problem: Problem;
  subject?: string;
  /** Labels of the host's remedies, offered first; the dialog closes with the label chosen. */
  remedies: string[];
  /** Link relations the host carries out itself (`current`, say); the dialog closes with the relation. */
  handledLinks: string[];
}

/**
 * The plan's `ErrorPresenter` for Angular (INC-01d4b), drawing what core's `presentProblem` makes of an
 * RFC 9457 problem, the same as the React host: title, detail, field errors, code, the host's remedies
 * first, then the problem's links. A link the host handles closes the dialog with its relation; any
 * other opens its page, so a new remedy from the server shows up with no change here.
 * *Ask the assistant* (INC-03e) closes the dialog and asks the assistant panel what the problem means.
 */
@Component({
  selector: 'app-error-presenter',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [MatDialogTitle, MatDialogContent, MatDialogActions, MatButton, MatIcon],
  template: `
    <h2 mat-dialog-title style="display: flex; align-items: center; gap: 10px">
      <mat-icon style="color: var(--app-error)">sync_problem</mat-icon>{{ presented.title }}
    </h2>
    <mat-dialog-content>
      @if (data.subject) {
        <p style="font-weight: 500">{{ data.subject }}</p>
      }
      @if (presented.detail) {
        <p>{{ presented.detail }}</p>
      }
      @if (presented.fieldErrors.length) {
        <ul>
          @for (error of presented.fieldErrors; track error.pointer) {
            <li><code>{{ error.pointer }}</code>: {{ error.detail }}</li>
          }
        </ul>
      }
      @if (presented.code) {
        <p style="color: #777; font-size: 0.8rem">Code: {{ presented.code }}</p>
      }
    </mat-dialog-content>
    <mat-dialog-actions>
      @for (remedy of data.remedies; track remedy; let first = $first) {
        @if (first) {
          <button mat-flat-button (click)="ref.close(remedy)">{{ remedy }}</button>
        } @else {
          <button mat-stroked-button (click)="ref.close(remedy)">{{ remedy }}</button>
        }
      }
      @for (action of presented.actions; track action.relation) {
        <button mat-stroked-button (click)="follow(action)">{{ action.label }}</button>
      }
      <button mat-stroked-button (click)="askAssistant()"><mat-icon>smart_toy</mat-icon>Ask the assistant</button>
      <button mat-button (click)="ref.close()">Close</button>
    </mat-dialog-actions>
  `,
})
export class ErrorPresenterComponent {
  readonly data = inject<ErrorPresenterData>(MAT_DIALOG_DATA);
  readonly ref = inject(MatDialogRef<ErrorPresenterComponent, string>);
  readonly presented = presentProblem(this.data.problem);
  private readonly events = inject(EventService);

  askAssistant() {
    this.ref.close();
    this.events.emitAskAssistantEvent(explainProblemPrompt(this.data.problem, this.data.subject));
  }

  follow(action: ProblemAction) {
    if (this.data.handledLinks.includes(action.relation)) {
      this.ref.close(action.relation);
    } else {
      window.open(action.href, '_blank', 'noopener');
    }
  }
}
