import { Component, ChangeDetectionStrategy } from '@angular/core';
import { AsyncPipe } from '@angular/common';
import { Observable } from 'rxjs';
import { MatDialog } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { environment } from 'src/environments/environment';
import { ConfigurationComponent } from '../configuration/configuration.component';
import { EventService } from '../eventservice/event.service';
import { ThemeService } from '../theme/theme.service';
import { AppearanceDialogComponent } from '../theme/appearance-dialog.component';
import { AppConfigService } from '../app-config/app-config.service';
import { BoardSwitcherComponent } from '../board-switcher/board-switcher.component';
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
 * The app bar: the boards, and what concerns the whole app, whichever board is open (INC-11c, INC-16a). What concerns the board on
 * screen is beside its title, in BoardBannerComponent.
 */
@Component({
    selector: 'app-menu',
    templateUrl: './menu.component.html',
    styleUrls: ['./menu.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [MatToolbar, RbacDirective, MatAnchor, MatButton, MatIconButton, MatMenu, MatMenuItem, MatMenuTrigger, MatIcon, AsyncPipe, MatTooltip, SyncStatusComponent, BoardSwitcherComponent]
})
export class MenuComponent {
  visible = true;

  agentPanelOpen = false;
  editing$: Observable<HostEditingView>;
  readonly helpUrl = environment.helpUrl;

  constructor(
    public dialog: MatDialog,
    private eventService: EventService,
    private router: Router,
    public themeService: ThemeService,
    public appConfigService: AppConfigService,
    private syncController: SyncController,
    private boardEditing: BoardEditingService
  ) {
    this.editing$ = this.boardEditing.view$;
    this.eventService.listenForCloseAgentPanelEvent().subscribe(() => {
      this.agentPanelOpen = false;
    });
  }

  openConfigDialog() {
    this.dialog.open(ConfigurationComponent, {
      width: '1100px',
      // MDC's dialog surface defaults to max-width: 560px regardless of the
      // `width` above, which was silently clamping this dialog — override
      // it explicitly, capped to the viewport for narrow windows.
      maxWidth: '95vw',
      // One height whatever the tab shows, the same as the React host: a centered dialog that took the height of its
      // tab jumped at the top and the bottom each time the tab changed. A long tab scrolls inside it.
      height: 'min(720px, calc(100vh - 64px))',
    });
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

  openAppearance() {
    this.dialog.open(AppearanceDialogComponent, { width: '440px', maxWidth: '95vw', ariaLabelledBy: 'appearance-title' });
  }

  async logout() {
    sessionStorage.removeItem(environment.sessionToken);
    await this.syncController.sync.signOut();
    this.router.navigateByUrl('');
  }
}
