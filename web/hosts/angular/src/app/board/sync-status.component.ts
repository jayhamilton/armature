import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIcon } from '@angular/material/icon';
import { MatTooltip } from '@angular/material/tooltip';
import type { SyncView } from '@armature/core';
import { ErrorPresenterComponent, type ErrorPresenterData } from '../shared/error-presenter/error-presenter.component';
import { SyncController } from './sync-controller.service';

/** What each state looks like, and what it says to someone who hovers or uses a screen reader. */
const LOOKS: Readonly<Record<SyncView['kind'], { icon: string; label: string; hint: string }>> = {
  standalone: { icon: 'devices', label: 'On this device', hint: 'Boards are kept in this browser only' },
  'signed-out': { icon: 'login', label: 'Sign in to sync', hint: 'Your changes are kept here and sync once you sign in' },
  syncing: { icon: 'sync', label: 'Syncing', hint: 'Sending your changes' },
  synced: { icon: 'cloud_done', label: 'Synced', hint: 'Every change is saved on the server' },
  offline: { icon: 'cloud_off', label: 'Offline', hint: 'Your changes are kept here and sync when you are back online' },
  conflict: { icon: 'sync_problem', label: 'Sync conflict', hint: 'A board changed somewhere else; choose what to keep' },
  error: { icon: 'error_outline', label: 'Sync error', hint: 'The server refused a change; see what happened' },
};

const REAPPLY = 'Reapply my changes';
const DISCARD = 'Discard my changes';

/**
 * The sync status indicator for Angular (INC-01d4b), the same as the React host's: core's sync machine
 * through the sync controller. Where the person can act (sign in, resolve a conflict) it is a button; a
 * conflict or an error opens the `ErrorPresenter` with the remedies.
 */
@Component({
  selector: 'app-sync-status',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [MatButton, MatIcon, MatTooltip],
  styles: `
    .sync-status { display: inline-flex; }
    .sync-status mat-icon { flex: none; width: 20px; height: 20px; font-size: 20px; }
  `,
  template: `
    <span role="status" aria-label="Sync status" class="sync-status" [class.sync-quiet]="view().kind === 'synced'">
      @if (actionable()) {
        <button mat-button [matTooltip]="look().hint" (click)="act()" style="color: inherit">
          <mat-icon>{{ look().icon }}</mat-icon><span class="sync-label">{{ look().label }}</span>
        </button>
      } @else {
        <span [matTooltip]="look().hint" style="display: inline-flex; align-items: center; gap: 6px; padding: 0 8px; font-size: 0.85rem">
          <mat-icon>{{ look().icon }}</mat-icon><span class="sync-label">{{ look().label }}</span>
        </span>
      }
    </span>
  `,
})
export class SyncStatusComponent {
  private readonly controller = inject(SyncController);
  private readonly dialog = inject(MatDialog);
  readonly view = this.controller.view;
  readonly look = computed(() => LOOKS[this.view().kind]);
  readonly actionable = computed(() => this.view().kind === 'signed-out' || 'problem' in this.view());

  async act() {
    const view = this.view();
    if (view.kind === 'signed-out') {
      this.controller.sync.signIn();
      return;
    }
    if (!('problem' in view) || !view.problem || !view.boardId) return;
    const boardId = view.boardId;
    const title = await this.controller.sync.titleOf(boardId);
    const data: ErrorPresenterData = {
      problem: view.problem,
      ...(title ? { subject: `Board: ${title}` } : {}),
      remedies: [view.kind === 'conflict' ? REAPPLY : DISCARD],
      handledLinks: ['current'],
    };
    this.dialog
      .open<ErrorPresenterComponent, ErrorPresenterData, string>(ErrorPresenterComponent, { data, width: '560px' })
      .afterClosed()
      .subscribe((choice) => {
        if (choice === REAPPLY) void this.controller.sync.reapply(boardId);
        if (choice === DISCARD || choice === 'current') void this.controller.sync.reload(boardId);
      });
  }
}
