import { Component, OnDestroy, OnInit, ViewChild, ChangeDetectionStrategy } from '@angular/core';
import { MatDrawer, MatDrawerContainer } from '@angular/material/sidenav';
import { BoardService } from '../board/board.service';
import { Hiearchy, IBoardCollection } from '../board/board.model';
import { EventService } from '../eventservice/event.service';
import { AppConfigService } from '../app-config/app-config.service';
import { SidelayoutComponent } from '../layout/layout.component';
import { BoardComponent } from '../board/board.component';
import { ConfigPanelComponent } from '../config-panel/config-panel.component';
import { LibraryComponent } from '../library/library.component';
import { HelpPanelComponent } from '../help-panel/help-panel.component';
import { AgentPanelComponent } from '../agent/agent-panel.component';
import { Subscription } from 'rxjs';

@Component({
    selector: 'app-sidenav',
    templateUrl: './sidenav.component.html',
    styleUrls: ['./sidenav.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [MatDrawerContainer, MatDrawer, SidelayoutComponent, BoardComponent, ConfigPanelComponent, LibraryComponent, HelpPanelComponent, AgentPanelComponent]
})
export class SidenavComponent implements OnInit, OnDestroy {
  @ViewChild('layout') public layout!: MatDrawer;
  @ViewChild('configPanel') public configPanel!: MatDrawer;
  @ViewChild('library') public library!: MatDrawer;
  @ViewChild('helpPanel') public helpPanel!: MatDrawer;
  @ViewChild('agentPanel') public agentPanel!: MatDrawer;
  private openConfigInstanceId: number = -1;

  // Drives .library-collapsed on .library-panel-container in
  // sidenav.component.scss, which is what actually controls the library
  // drawer's width (LibraryComponent itself just fills whatever width its
  // ancestor drawer container resolves to - it can't set that width from
  // inside, since CSS custom properties don't inherit upward).
  libraryCollapsed = false;
  private libraryCollapsedSub?: Subscription;

  constructor(
    private eventService: EventService,
    private boardService: BoardService,
    private appConfigService: AppConfigService
  ) {
    this.setupEventListeners();
  }

  ngOnInit(): void {
    this.libraryCollapsedSub = this.appConfigService.libraryPanelCollapsed$.subscribe((value) => {
      this.libraryCollapsed = value;
    });
  }

  ngOnDestroy(): void {
    this.libraryCollapsedSub?.unsubscribe();
  }

  toggleLayout() {
    if (!this.layout.opened) {
      this.configPanel.close();
      this.library.close();
      this.helpPanel.close();
      this.agentPanel.close();
    }
    this.layout.toggle();
  }

  toggleLibrary() {
    if (!this.library.opened) {
      this.configPanel.close();
      this.layout.close();
      this.helpPanel.close();
      this.agentPanel.close();
    }
    this.library.toggle();
  }

  // Bound to (openedChange) on every mode="side" drawer
  // (#layout, #configPanel, #library, #helpPanel, #agentPanel) - all of
  // them push/resize the board rather than overlay it, since the board sits
  // nested inside all of their content areas. mode="over" was tried for the
  // four utility panels first, but its slide is barely perceptible next to
  // #layout's — mode="side" additionally animates the board's own
  // margin/width, which is what actually reads as a real transition, not
  // just the panel itself moving. That resize is a CSS transition, not a
  // browser window resize, but ngx-charts only re-measures its container on
  // the window's native 'resize' event — so without this, gadget charts
  // stay sized for the old (drawer-open) width until an actual window
  // resize or full page reload. openedChange fires once the drawer's
  // open/close animation has finished, so the board has already reached its
  // final width by the time this dispatches.
  onPushDrawerAnimationDone() {
    window.dispatchEvent(new Event('resize'));
  }

  // Bound to <mat-drawer #configPanel (closed)>. Fires whenever the drawer
  // actually finishes closing — close button, escape key,
  // or being closed programmatically (e.g. toggleLayout() above) — so it's
  // the single reliable place to tell the gadget that was being configured
  // to exit config mode, regardless of how the panel got closed.
  onConfigPanelClosed() {
    this.eventService.emitConfigPanelClosedEvent({ data: { instanceId: this.openConfigInstanceId } });
  }

  /** With no board left there is nothing for a panel to act on. */
  private closeWithoutBoards() {
    this.boardService.getBoardCollection().subscribe(({ boardList }: IBoardCollection) => {
      if (boardList.some((board) => board.relationship === Hiearchy.PARENT)) return;
      for (const panel of [this.layout, this.library, this.configPanel, this.helpPanel, this.agentPanel]) panel?.close();
    });
  }

  setupEventListeners() {
    this.eventService
      .listenForBoardSideLayoutEvent().subscribe((event) => {
        this.toggleLayout();
      });

    this.eventService.listenForOpenConfigPanelEvent().subscribe((event) => {
      this.openConfigInstanceId = event.data.instanceId;
      this.layout.close();
      this.library.close();
      this.helpPanel.close();
      this.agentPanel.close();
      this.configPanel.open();
    });

    this.eventService.listenForCloseConfigPanelEvent().subscribe(() => {
      this.configPanel.close();
    });

    this.eventService.listenForLibraryOpenMenuEvent().subscribe(() => {
      this.toggleLibrary();
    });

    this.eventService.listenForCloseLibraryPanelEvent().subscribe(() => {
      this.library.close();
    });

    this.eventService.listenForOpenHelpPanelEvent().subscribe(() => {
      this.layout.close();
      this.library.close();
      this.configPanel.close();
      this.agentPanel.close();
      this.helpPanel.open();
    });

    this.eventService.listenForCloseHelpPanelEvent().subscribe(() => {
      this.helpPanel.close();
    });

    this.eventService.listenForOpenAgentPanelEvent().subscribe(() => {
      this.layout.close();
      this.library.close();
      this.configPanel.close();
      this.helpPanel.close();
      this.agentPanel.open();
    });

    this.eventService.listenForCloseAgentPanelEvent().subscribe(() => {
      this.agentPanel.close();
    });

    this.eventService.listenForBoardDeletedCompleteEvent().subscribe(() => this.closeWithoutBoards());
    this.eventService.listenForBoardsChangedElsewhereEvent().subscribe(() => this.closeWithoutBoards());
  }
}
