import { Component, OnInit, ChangeDetectionStrategy } from '@angular/core';
import { SyncController } from '../board/sync-controller.service';
import { MenuComponent } from '../menu/menu.component';
import { SidenavComponent } from '../sidenav/sidenav.component';
import { BoardBannerComponent } from '../board-banner/board-banner.component';
import { ThemeService } from '../theme/theme.service';

@Component({
    selector: 'app-home',
    templateUrl: './home.component.html',
    styleUrls: ['./home.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [MenuComponent, SidenavComponent, BoardBannerComponent]
})
export class HomeComponent implements OnInit {
  constructor(
    private syncController: SyncController,
    private themes: ThemeService
  ) {}

  ngOnInit(): void {
    void this.syncController.sync.connect().then((connection) => {
      if (connection === 'signed-in') void this.themes.follow(this.syncController.sync.appearance());
    });
  }

}
