import { ChangeDetectionStrategy, Component, inject, input } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import type { HelpSource, HelpSources } from '@armature/core';
import { environment } from 'src/environments/environment';
import { EventService } from '../eventservice/event.service';

/**
 * `help-sources`: the guide's sections an assistant reply drew on (SPEC-INC-18, 18d). Each opens where it lives: a
 * user guide section in the help panel, a developer guide section on the guides site.
 */
@Component({
  selector: 'app-help-sources-card',
  standalone: true,
  imports: [MatButtonModule, MatIconModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let shown = sources()?.cited?.length ? sources()!.cited : (sources()?.read ?? []);
    @if (shown.length) {
      <div class="agent-panel__component-card">
        <div class="agent-panel__component-label">{{ sources()!.cited.length ? 'Sources' : 'Help read' }}</div>
        <ul class="agent-panel__help-sources">
          @for (source of shown; track source.href) {
            <li>
              <button mat-button (click)="open(source)">
                <mat-icon>{{ source.guide === 'developer' && source.site ? 'open_in_new' : 'menu_book' }}</mat-icon>
                {{ source.heading }}
              </button>
            </li>
          }
        </ul>
      </div>
    }
  `,
  styles: [
    `.agent-panel__help-sources { list-style: none; margin: 0; padding: 0; }`,
    `.agent-panel__help-sources button { justify-content: flex-start; text-align: left; }`,
  ],
})
export class HelpSourcesCardComponent {
  readonly sources = input<HelpSources | undefined>(undefined);

  private readonly events = inject(EventService);

  open(source: HelpSource): void {
    if (source.guide === 'developer' && source.site) {
      window.open(new URL(source.site, environment.helpUrl).href, '_blank', 'noopener,noreferrer');
      return;
    }
    this.events.emitOpenHelpPanelEvent({ data: { title: source.heading, helpTopic: source.topic, anchor: source.anchor } });
  }
}
