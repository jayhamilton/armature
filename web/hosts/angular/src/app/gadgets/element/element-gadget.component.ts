import {
  ChangeDetectionStrategy,
  ChangeDetectorRef,
  Component,
  CUSTOM_ELEMENTS_SCHEMA,
  ElementRef,
  OnDestroy,
  ViewChild,
} from '@angular/core';
import { CdkDrag } from '@angular/cdk/drag-drop';
import { MatCard, MatCardContent } from '@angular/material/card';
import { commandsOf, type CommandLink } from '@armature/core';
import { defineGadgetElement } from '@armature/elements';
import { BoardService } from 'src/app/board/board.service';
import { SyncController } from 'src/app/board/sync-controller.service';
import { GadgetDragDirective } from 'src/app/board/gadget-drag.directive';
import { EventService } from 'src/app/eventservice/event.service';
import { GadgetBase } from '../common/gadget-common/gadget-base/gadget.base';
import { IGadget } from '../common/gadget-common/gadget-base/gadget.model';
import { GadgetHeaderComponent } from '../common/gadget-common/gadget-header/gadget-header.component';

/** The properties every gadget element takes (ADR-0015). */
type GadgetElementNode = HTMLElement & { config: Record<string, unknown>; data: unknown };

/** Shorter cards for gadgets that show one value. */
const CONTENT_HEIGHT: Record<string, number> = { StatisticComponent: 160 };

/**
 * A built in gadget drawn by its custom element from `@armature/elements` (INC-04e): the card and its
 * header are this host's, the body is the element every host shares. Its data is read through `arm:data`
 * with the session and read again when the board's event stream says it changed.
 */
@Component({
  selector: 'app-element-gadget',
  template: `
    <mat-card cdkDrag>
      <app-gadget-header
        [title]="title"
        [subtitle]="subtitle"
        [iconpath]="icon"
        (removeEvent)="remove()"
        [inConfig]="inConfig"
        [gadgetInstanceId]="instanceId"
        [gadgetPropertyPages]="propertyPages"
        [gadgetTags]="tags"
        [propertyChangeCallback]="propertyChangeEvent.bind(this)"
        [helpTopic]="helpTopic"
        [commands]="commands"
        (toggleConfigModeEvent)="toggleConfigMode()">
      </app-gadget-header>
      <mat-card-content class="element-content" [style.height.px]="contentHeight">
        <div class="element-body" #body></div>
      </mat-card-content>
    </mat-card>
  `,
  styles: `
    mat-card-content.element-content {
      width: 100%;
      overflow: hidden;
      box-sizing: border-box;
    }
    .element-body {
      width: 100%;
      height: 100%;
    }
  `,
  changeDetection: ChangeDetectionStrategy.Eager,
  imports: [MatCard, CdkDrag, GadgetDragDirective, GadgetHeaderComponent, MatCardContent],
  schemas: [CUSTOM_ELEMENTS_SCHEMA],
})
export class ElementGadgetComponent extends GadgetBase implements OnDestroy {
  @ViewChild('body', { static: true }) private body!: ElementRef<HTMLElement>;

  helpTopic = '';
  /** The commands the gadget offers with its data now (INC-06d). */
  commands: readonly CommandLink[] = [];
  contentHeight = 380;
  private element: GadgetElementNode | undefined;
  private dataLink: { readonly href: string; readonly boardId: string } | undefined;
  private data: unknown = undefined;
  private stopFollowing: (() => void) | undefined;
  private destroyed = false;

  constructor(
    private eventService: EventService,
    private boardService: BoardService,
    private syncController: SyncController,
    private changeDetectorRef: ChangeDetectorRef
  ) {
    super();
  }

  override initializeConfiguration(gadgetData: IGadget) {
    super.initializeConfiguration(gadgetData);
    this.componentType = gadgetData.componentType;
    // A contributed type's own topic on the server (INC-06d), else the built in page by componentType.
    this.helpTopic = gadgetData.helpTopic ?? gadgetData.componentType
      .replace(/Component$/, '')
      .replace(/([a-z])([A-Z])/g, '$1-$2')
      .toLowerCase();
    this.contentHeight = CONTENT_HEIGHT[gadgetData.componentType] ?? 380;
    this.dataLink = gadgetData.dataLink;
    void this.mount();
    this.followData();
  }

  remove() {
    this.eventService.emitGadgetDeleteEvent({ data: this.instanceId });
  }

  propertyChangeEvent(propertiesJSON: string) {
    this.mergePropertyValues(JSON.parse(propertiesJSON));
    this.render();
    this.boardService.savePropertyPageConfigurationToDestination(propertiesJSON, this.instanceId);
  }

  ngOnDestroy(): void {
    this.destroyed = true;
    this.stopFollowing?.();
  }

  private async mount(): Promise<void> {
    const tag = await defineGadgetElement(this.componentType);
    if (!tag || this.destroyed) return;
    this.element = document.createElement(tag) as GadgetElementNode;
    this.element.setAttribute('data-testid', 'gadget-element');
    this.body.nativeElement.replaceChildren(this.element);
    this.render();
  }

  private render(): void {
    if (!this.element) return;
    const config: Record<string, unknown> = { title: this.title };
    for (const page of this.propertyPages ?? []) {
      for (const property of page.properties ?? []) {
        config[property.key] = property.value;
      }
    }
    this.element.config = config;
    this.element.data = this.data;
  }

  private followData(): void {
    const link = this.dataLink;
    if (!link || !this.syncController.sync.signedIn) return;
    const read = () =>
      this.syncController.sync
        .gadgetData()
        .read(link.href)
        .then((resource) => {
          if (this.destroyed) return;
          this.data = resource?.value;
          this.commands = commandsOf(resource);
          this.render();
          // A read ends outside any event Angular sees (the app is zoneless), so the header's menu is
          // checked again here.
          this.changeDetectorRef.markForCheck();
        })
        .catch(() => undefined);
    void read();
    this.stopFollowing = this.syncController.sync.boardEvents().follow(link.boardId, (event) => {
      if (event.type === 'reset' || (event.type === 'gadget-data-changed' && event.dataHref === link.href)) void read();
    });
  }
}
