import { Component, ChangeDetectionStrategy } from '@angular/core';
import { AsyncPipe } from '@angular/common';
import { Observable } from 'rxjs';
import { MatDialog } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { environment } from 'src/environments/environment';
import { ConfigurationComponent } from '../configuration/configuration.component';
import { EventService } from '../eventservice/event.service';
import { ThemeService } from '../theme/theme.service';
import { AppConfigService } from '../app-config/app-config.service';
import { BoardService } from '../board/board.service';
import { BoardType, IBoard } from '../board/board.model';
import { MatToolbar } from '@angular/material/toolbar';
import { RbacDirective } from '../_authorization/rbac.directive';
import { MatAnchor, MatButton, MatIconButton } from '@angular/material/button';
import { MatMenu, MatMenuItem, MatMenuTrigger } from '@angular/material/menu';
import { MatIcon } from '@angular/material/icon';
import { MatTooltip } from '@angular/material/tooltip';
import { SyncStatusComponent } from '../board/sync-status.component';
import { SyncController } from '../board/sync-controller.service';
import { BoardEditingService, type HostEditingView } from '../board/board-editing.service';

/**
 * The app bar: what concerns the whole app, whichever board is open (INC-11c). What concerns the board on
 * screen is beside its title, in BoardBannerComponent.
 */
@Component({
    selector: 'app-menu',
    templateUrl: './menu.component.html',
    styleUrls: ['./menu.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [MatToolbar, RbacDirective, MatAnchor, MatButton, MatIconButton, MatMenu, MatMenuItem, MatMenuTrigger, MatIcon, AsyncPipe, MatTooltip, SyncStatusComponent]
})
export class MenuComponent {
  visible = true;

  // Without a board there is no board menu to open.
  boardExists = false;
  agentPanelOpen = false;
  editing$: Observable<HostEditingView>;
  readonly helpUrl = environment.helpUrl;

  constructor(
    public dialog: MatDialog,
    private eventService: EventService,
    private router: Router,
    public themeService: ThemeService,
    public appConfigService: AppConfigService,
    private boardService: BoardService,
    private syncController: SyncController,
    private boardEditing: BoardEditingService
  ) {
    this.editing$ = this.boardEditing.view$;
    this.refreshBoardExists();

    this.eventService.listenForBoardCreatedCompleteEvent().subscribe(() => {
      this.refreshBoardExists();
    });

    this.eventService.listenForBoardDeletedCompleteEvent().subscribe(() => {
      this.refreshBoardExists();
    });

    this.eventService.listenForBoardsChangedElsewhereEvent().subscribe(() => this.refreshBoardExists());

    this.eventService.listenForCloseAgentPanelEvent().subscribe(() => {
      this.agentPanelOpen = false;
    });
  }

  private refreshBoardExists() {
    this.boardService.getLastSelectedBoard().subscribe((board: IBoard) => {
      this.boardExists = board?.id !== BoardType.EMPTYBOARDCOLLECTION;
    });
  }

  openConfigDialog() {
    this.dialog.open(ConfigurationComponent, {
      width: '1100px',
      // MDC's dialog surface defaults to max-width: 560px regardless of the
      // `width` above, which was silently clamping this dialog — override
      // it explicitly, capped to the viewport for narrow windows.
      maxWidth: '95vw',
    });
  }

  toggleMenu() {
    this.eventService.emitBoardMenuSideNavClickEvent();
  }

  toggleAgentPanel() {
    if (this.agentPanelOpen) {
      this.eventService.emitCloseAgentPanelEvent();
      this.agentPanelOpen = false;
      return;
    }

    this.agentPanelOpen = true;
    this.eventService.emitOpenAgentPanelEvent();
  }

  toggleTheme() {
    this.themeService.toggleTheme();
  }

  async logout() {
    sessionStorage.removeItem(environment.sessionToken);
    await this.syncController.sync.signOut();
    this.router.navigateByUrl('');
  }
}
