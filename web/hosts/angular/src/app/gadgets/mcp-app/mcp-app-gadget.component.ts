import {
  ChangeDetectionStrategy,
  ChangeDetectorRef,
  Component,
  ElementRef,
  OnDestroy,
  ViewChild,
} from '@angular/core';
import { CdkDrag } from '@angular/cdk/drag-drop';
import { MatCard, MatCardContent } from '@angular/material/card';
import {
  appLinkOf,
  commandsOf,
  McpAppGadgetClient,
  mountMcpAppGadget,
  type CommandLink,
  type McpAppResource,
  type MountedMcpAppGadget,
} from '@armature/core';
import { BoardService } from 'src/app/board/board.service';
import { SyncController } from 'src/app/board/sync-controller.service';
import { GadgetDragDirective } from 'src/app/board/gadget-drag.directive';
import { EventService } from 'src/app/eventservice/event.service';
import { GadgetBase } from '../common/gadget-common/gadget-base/gadget.base';
import { IGadget } from '../common/gadget-common/gadget-base/gadget.model';
import { GadgetHeaderComponent } from '../common/gadget-common/gadget-header/gadget-header.component';

/**
 * A gadget drawn by a capability's own MCP App (INC-07d, ADR-0030): the card and its header are this host's, the
 * body is the service's view in a sandboxed iframe. The view and its trust level come from the gadget data's
 * `arm:app`; its data is the gadget's data, sent again whenever the board's event stream says it changed. Core
 * checks every message the view sends against its trust level, and the server checks its tool calls again.
 */
@Component({
  selector: 'app-mcp-app-gadget',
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
      <mat-card-content class="gadget-body">
        <div class="mcp-app-gadget" data-testid="mcp-app-gadget" [attr.data-trust]="trust" [attr.data-ready]="ready">
          @if (message) {
            <p class="mcp-app-gadget__message" data-testid="mcp-app-message">{{ message }}</p>
          }
          <iframe #frame class="mcp-app-gadget__frame" sandbox="allow-scripts" [title]="title"
            data-testid="mcp-app-frame"></iframe>
        </div>
      </mat-card-content>
    </mat-card>
  `,
  styles: `
    .mcp-app-gadget__frame {
      width: 100%;
      min-height: 160px;
      border: 0;
    }
  `,
  changeDetection: ChangeDetectionStrategy.Eager,
  imports: [MatCard, CdkDrag, GadgetDragDirective, GadgetHeaderComponent, MatCardContent],
})
export class McpAppGadgetComponent extends GadgetBase implements OnDestroy {
  @ViewChild('frame', { static: true }) private frame!: ElementRef<HTMLIFrameElement>;

  helpTopic = 'mcp-app';
  commands: readonly CommandLink[] = [];
  trust: string | undefined;
  ready = 'false';
  message: string | undefined;
  private dataLink: { readonly href: string; readonly boardId: string } | undefined;
  private data: unknown = undefined;
  private appHref: string | undefined;
  private mounted: MountedMcpAppGadget | undefined;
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
    this.helpTopic = gadgetData.helpTopic ?? 'mcp-app';
    this.dataLink = gadgetData.dataLink;
    this.followData();
  }

  /** The app keeps running while its card's title or properties change; only another data source starts it again. */
  override updateConfiguration(gadgetData: IGadget): boolean {
    if (gadgetData.dataLink?.href !== this.dataLink?.href || gadgetData.dataLink?.boardId !== this.dataLink?.boardId) return false;
    this.setConfiguration(gadgetData);
    this.helpTopic = gadgetData.helpTopic ?? 'mcp-app';
    this.changeDetectorRef.markForCheck();
    return true;
  }

  remove() {
    this.eventService.emitGadgetDeleteEvent({ data: this.instanceId });
  }

  propertyChangeEvent(propertiesJSON: string) {
    this.mergePropertyValues(JSON.parse(propertiesJSON));
    this.boardService.savePropertyPageConfigurationToDestination(propertiesJSON, this.instanceId);
  }

  ngOnDestroy(): void {
    this.destroyed = true;
    this.stopFollowing?.();
    this.mounted?.unmount();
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
          const appHref = appLinkOf(resource);
          if (appHref && appHref !== this.appHref) {
            this.appHref = appHref;
            void this.mountApp(appHref);
          } else {
            this.mounted?.update(this.data);
          }
          // Zoneless: a read ends outside any event Angular sees, so the header's menu is checked again here.
          this.changeDetectorRef.markForCheck();
        })
        .catch(() => undefined);
    void read();
    this.stopFollowing = this.syncController.sync.boardEvents().follow(link.boardId, (event) => {
      if (event.type === 'reset' || (event.type === 'gadget-data-changed' && event.dataHref === link.href)) void read();
    });
  }

  private async mountApp(appHref: string): Promise<void> {
    const client = new McpAppGadgetClient(this.syncController.sync.session());
    let app: McpAppResource;
    try {
      app = await client.read(appHref);
    } catch (error) {
      this.show(error instanceof Error ? error.message : String(error));
      return;
    }
    if (this.destroyed) return;
    this.trust = app.trust;
    this.mounted?.unmount();
    this.ready = 'false';
    this.mounted = mountMcpAppGadget(this.frame.nativeElement, app, this.data, {
      callTool: (name, args) => client.callTool(app, name, args),
      onReady: () => {
        this.ready = 'true';
        this.changeDetectorRef.markForCheck();
      },
      onRefused: (refused) => this.show(`The app asked for something it may not do: ${refused.reason}.`),
      onError: (error) => this.show(error.message),
    });
    this.changeDetectorRef.markForCheck();
  }

  private show(message: string): void {
    this.message = message;
    this.changeDetectorRef.markForCheck();
  }
}
