import { AsyncPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { MatDialogActions, MatDialogClose, MatDialogContent, MatDialogTitle } from '@angular/material/dialog';
import { MatIcon } from '@angular/material/icon';
import { ThemeService } from './theme.service';

/**
 * Appearance (SPEC-INC-17): one theme for the whole app, chosen from the account menu. A theme takes effect as soon as
 * it is picked, so the person sees it before closing the dialog. Each choice has a small picture of the theme, drawn in
 * its own values: its page, its top bar, and its first three chart colors.
 */
@Component({
  selector: 'app-appearance-dialog',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AsyncPipe, MatButton, MatDialogActions, MatDialogClose, MatDialogContent, MatDialogTitle, MatIcon],
  template: `
    <h2 mat-dialog-title id="appearance-title">Appearance</h2>
    <mat-dialog-content>
      <p class="appearance-intro">Your theme, for every board you open.</p>
      <div class="appearance-themes" role="radiogroup" aria-label="Theme">
        @for (theme of themes.all(); track theme.id) {
          @let chosen = (themes.theme$ | async)?.id === theme.id;
          <button
            type="button"
            role="radio"
            class="appearance-theme"
            [attr.aria-checked]="chosen"
            (click)="themes.setTheme(theme.id)"
          >
            <span class="appearance-preview" aria-hidden="true" [style.background]="theme.tokens['background']">
              <span class="appearance-preview-bar" [style.background]="theme.tokens['bar']" [style.box-shadow]="'0 1px 0 ' + theme.tokens['border']"></span>
              <span class="appearance-preview-colors">
                <span [style.background]="theme.tokens['subject-1']"></span>
                <span [style.background]="theme.tokens['subject-2']"></span>
                <span [style.background]="theme.tokens['subject-3']"></span>
              </span>
            </span>
            <span class="appearance-words">
              <span class="appearance-name">{{ theme.displayName }}</span>
              <span class="appearance-description">{{ theme.description }}</span>
            </span>
            @if (chosen) {
              <mat-icon class="appearance-check">check</mat-icon>
            }
          </button>
        }
      </div>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Close</button>
    </mat-dialog-actions>
  `,
})
export class AppearanceDialogComponent {
  constructor(readonly themes: ThemeService) {}
}
