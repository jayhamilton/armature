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
import { MatButton } from '@angular/material/button';
import { MatCard, MatCardContent } from '@angular/material/card';
import { commandsOf, followGadgetData, type CommandLink, type FollowedGadgetData, type GadgetDataState } from '@armature/core';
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

/**
 * A built in gadget drawn by its custom element from `@armature/elements` (INC-04e): the card and its
 * header are this host's, the body is the element every host shares. Its data is read through `arm:data`
 * with the session and read again when the board's event stream says it changed.
 */
@Component({
  selector: 'app-element-gadget',
  template: `
    <mat-card cdkDrag class="gadget-card" [class.gadget-card--tinted]="look.tinted" [class.gadget-card--transparent]="look.transparent" [style.--app-subject]="look.subject">
      <app-gadget-header
        [title]="title"
        [subtitle]="subtitle"
        [iconpath]="icon"
        (removeEvent)="remove()"
        [inConfig]="inConfig"
        [gadgetInstanceId]="instanceId"
        [gadgetPropertyPages]="propertyPages"
        [gadgetType]="componentType"
        [propertyChangeCallback]="propertyChangeEvent.bind(this)"
        [helpTopic]="helpTopic"
        [commands]="commands"
        (toggleConfigModeEvent)="toggleConfigMode()">
      </app-gadget-header>
      <mat-card-content class="gadget-body" [style.height.px]="look.height">
        <div class="gadget-data">
          <div class="gadget-data-body" [hidden]="!drawn" #body></div>
          @if (state.status === 'loading') {
            <p class="gadget-data-notice gadget-data-loading">Reading the data source…</p>
          }
          @if (state.status === 'failed') {
            <div class="gadget-data-notice" [class.gadget-data-stale]="drawn" role="status">
              <span>@if (drawn) {Not up to date. }{{ state.message }}</span>
              <button mat-button color="primary" (click)="retry()">Try again</button>
            </div>
          }
        </div>
      </mat-card-content>
    </mat-card>
  `,
  changeDetection: ChangeDetectionStrategy.Eager,
  imports: [MatButton, MatCard, CdkDrag, GadgetDragDirective, GadgetHeaderComponent, MatCardContent],
  schemas: [CUSTOM_ELEMENTS_SCHEMA],
})
export class ElementGadgetComponent extends GadgetBase implements OnDestroy {
  @ViewChild('body', { static: true }) private body!: ElementRef<HTMLElement>;

  helpTopic = '';
  /** The commands the gadget offers with its data now (INC-06d). */
  commands: readonly CommandLink[] = [];
  private element: GadgetElementNode | undefined;
  /** What is known of its data source's value (INC-14a): the card says so when it is missing or old. */
  state: GadgetDataState = { status: 'none' };
  private dataLink: IGadget['dataLink'];
  private followed: FollowedGadgetData | undefined;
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
    void this.mount();
    this.follow(gadgetData.dataLink);
  }

  private follow(link: IGadget['dataLink']): void {
    this.dataLink = link;
    this.followed?.stop();
    this.followed = followGadgetData(this.syncController.sync, link, (state) => {
      this.state = state;
      this.commands = commandsOf(state.resource);
      this.render();
      // A read ends outside any event Angular sees (the app is zoneless), so the card is checked again here.
      this.changeDetectorRef.markForCheck();
    });
  }

  /** Whether the gadget is drawn: it has no data source, or its source has answered at least once. */
  get drawn(): boolean {
    return this.state.status === 'none' || this.state.resource !== undefined;
  }

  retry() {
    this.followed?.retry();
  }

  remove() {
    this.eventService.emitGadgetDeleteEvent({ data: this.instanceId });
  }

  propertyChangeEvent(propertiesJSON: string) {
    this.mergePropertyValues(JSON.parse(propertiesJSON));
    this.render();
    void this.boardService.savePropertyPageConfigurationToDestination(propertiesJSON, this.instanceId).then((saved) => {
      // The dataset may have been picked, changed, or taken away: the gadget follows the source it was saved with.
      const changed = saved?.dataLink?.href !== this.dataLink?.href || saved?.dataLink?.sourceId !== this.dataLink?.sourceId;
      if (saved && changed && !this.destroyed) this.follow(saved.dataLink);
    });
  }

  ngOnDestroy(): void {
    this.destroyed = true;
    this.followed?.stop();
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
    this.element.config = this.config();
    this.element.data = this.state.resource?.value;
  }
}
