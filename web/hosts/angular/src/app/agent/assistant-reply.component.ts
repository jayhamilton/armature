import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { marked } from 'marked';
import { assistantReplyLinks, helpPanelTarget, type HelpSources } from '@armature/core';
import { environment } from 'src/environments/environment';
import { EventService } from '../eventservice/event.service';

/**
 * An assistant reply, drawn as markdown (SPEC-INC-18, 18d): links, bold, and numbered steps show. A link to a section
 * of the user guide opens it in the help panel; a link to a section the guides do not have shows as its words.
 * Angular's own sanitizer cleans the HTML on the way in.
 */
@Component({
  selector: 'app-assistant-reply',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<div class="agent-panel__reply markdown-prose" (click)="open($event)" [innerHTML]="html()"></div>`,
  styles: [
    `.agent-panel__reply > :first-child { margin-top: 0; }`,
    `.agent-panel__reply > :last-child { margin-bottom: 0; }`,
  ],
})
export class AssistantReplyComponent {
  readonly content = input('');
  readonly sources = input<HelpSources | undefined>(undefined);

  private readonly events = inject(EventService);

  readonly html = computed(() =>
    assistantReplyLinks(marked.parse(this.content(), { async: false }) as string, this.sources(), environment.helpUrl),
  );

  open(event: MouseEvent): void {
    const link = (event.target as HTMLElement).closest('a');
    if (!link) return;
    const target = helpPanelTarget(link.getAttribute('href'));
    if (target) {
      event.preventDefault();
      this.events.emitOpenHelpPanelEvent({ data: { title: link.textContent ?? '', helpTopic: target.topic, anchor: target.anchor } });
      return;
    }
    // Angular's sanitizer may drop target="_blank", so an outside link is opened in a new tab here, never in place of the app.
    const href = link.getAttribute('href');
    if (href && /^https?:\/\//i.test(href)) {
      event.preventDefault();
      window.open(href, '_blank', 'noopener,noreferrer');
    }
  }
}
