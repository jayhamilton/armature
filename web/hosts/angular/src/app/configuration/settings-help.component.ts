import { ChangeDetectionStrategy, ChangeDetectorRef, Component, EventEmitter, Input, OnChanges, OnDestroy, Output, inject } from '@angular/core';
import { Subscription } from 'rxjs';
import { MatIconButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import type { HelpTopic } from '@armature/core';
import { HelpContentService } from '../help-panel/help-content.service';

/**
 * The help side panel of the Settings dialog: the page on the open tab, beside the tab.
 *
 * The app's own help panel sits behind the dialog's backdrop, and a modal dialog hides the rest of the page from
 * assistive technology, so the dialog shows the help itself, in the same panel style. It follows the tab: open it on
 * Endpoints, select Datasets, and it shows the Datasets page.
 */
@Component({
  selector: 'app-settings-help',
  templateUrl: './settings-help.component.html',
  styleUrls: ['./settings-help.component.scss'],
  changeDetection: ChangeDetectionStrategy.Eager,
  imports: [MatIcon, MatIconButton],
  host: { role: 'complementary', '[attr.aria-label]': '"Help: " + topic.title' }
})
export class SettingsHelpComponent implements OnChanges, OnDestroy {
  @Input({ required: true }) topic!: HelpTopic;
  @Output() closed = new EventEmitter<void>();

  html: string | undefined;
  failed = false;

  private readonly helpContent = inject(HelpContentService);
  private readonly changeDetectorRef = inject(ChangeDetectorRef);
  private loading?: Subscription;

  private shownTopic?: string;

  ngOnChanges(): void {
    // Loads only when the page changes, not each time a new topic object with the same page arrives.
    if (this.topic.helpTopic === this.shownTopic) return;
    this.shownTopic = this.topic.helpTopic;
    // A slow page for the tab before must not replace this one's.
    this.loading?.unsubscribe();
    this.html = undefined;
    this.failed = false;
    this.loading = this.helpContent.html(this.topic.helpTopic).subscribe({
      next: (html) => {
        this.html = html;
        this.changeDetectorRef.detectChanges();
      },
      error: () => {
        this.failed = true;
        this.changeDetectorRef.detectChanges();
      }
    });
  }

  ngOnDestroy(): void {
    this.loading?.unsubscribe();
  }
}
