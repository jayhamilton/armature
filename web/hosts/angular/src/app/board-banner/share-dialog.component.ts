import { ChangeDetectionStrategy, Component, Inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogActions, MatDialogClose, MatDialogContent, MatDialogTitle } from '@angular/material/dialog';
import { MatFormField, MatLabel } from '@angular/material/form-field';
import { MatIcon } from '@angular/material/icon';
import { MatInput } from '@angular/material/input';
import {
  BOARD_ROLES,
  memberLabel,
  ProblemError,
  type BoardRoleId,
  type ShareRow,
  type SharingTarget,
  type SharingView,
} from '@armature/core';
import { SyncController } from '../board/sync-controller.service';
import { SyncedBoardRepository } from '../board/synced-board.repository';

export interface ShareDialogData {
  readonly boardId: number;
  readonly boardTitle: string;
}

/** What went wrong, in words: a refusal's own detail, or that the server could not be reached. */
function reason(error: unknown): string {
  if (error instanceof ProblemError) return error.problem.detail ?? error.problem.title ?? 'The server refused the change.';
  if (error instanceof TypeError) return 'The server could not be reached. Nothing was changed.';
  return (error as Error).message;
}

/**
 * Who a board is shared with, sharing it, and taking a share back (SPEC-SHARE-01), straight with the server.
 * Opened from the board bar's **Share board** command, which shows only when the board offers `arm:share`.
 */
@Component({
  selector: 'app-share-dialog',
  templateUrl: './share-dialog.component.html',
  styleUrls: ['./share-dialog.component.scss'],
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, MatButton, MatDialogActions, MatDialogClose, MatDialogContent, MatDialogTitle, MatFormField, MatIcon, MatInput, MatLabel],
})
export class ShareDialogComponent implements OnInit {
  readonly roles = BOARD_ROLES;
  readonly label = memberLabel;
  readonly view = signal<SharingView | undefined>(undefined);
  readonly busy = signal(false);
  readonly error = signal('');
  person = '';
  role: BoardRoleId = 'board-viewer';
  private target?: SharingTarget;

  constructor(
    @Inject(MAT_DIALOG_DATA) readonly data: ShareDialogData,
    private readonly repository: SyncedBoardRepository,
    private readonly sync: SyncController
  ) {}

  async ngOnInit(): Promise<void> {
    try {
      const target = await this.repository.boards.sharingOf(this.data.boardId);
      if (!target) throw new Error('This board is not shared through a server.');
      this.target = target;
      this.view.set(await this.sync.sync.sharing().view(target));
    } catch (failure) {
      this.error.set(reason(failure));
    }
  }

  share(): Promise<void> {
    return this.change(() => this.sync.sync.sharing().share(this.target!, this.person, this.role));
  }

  remove(row: ShareRow): Promise<void> {
    return this.change(() => this.sync.sync.sharing().unshare(row.assignment));
  }

  private async change(step: () => Promise<unknown>): Promise<void> {
    if (!this.target) return;
    this.busy.set(true);
    this.error.set('');
    try {
      await step();
      this.view.set(await this.sync.sync.sharing().view(this.target));
      this.person = '';
    } catch (failure) {
      this.error.set(reason(failure));
    } finally {
      this.busy.set(false);
    }
  }
}
