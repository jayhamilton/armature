import type { HelpSource } from '@armature/core';
import { environment } from 'src/environments/environment';
import { eventService } from '../eventservice/event.service';

/**
 * Opens a section of the guides from the assistant (SPEC-INC-18, 18d): a user guide section in the help panel, at its
 * heading; a developer guide section on the guides site, in a new tab.
 */
export function openHelpSection(title: string, topic: string, anchor: string) {
  eventService.emitOpenHelpPanelEvent({ data: { title, helpTopic: topic, anchor } });
}

export function openHelpSource(source: HelpSource) {
  if (source.guide === 'developer' && source.site) {
    window.open(new URL(source.site, environment.helpUrl).href, '_blank', 'noopener,noreferrer');
    return;
  }
  openHelpSection(source.heading, source.topic, source.anchor);
}
