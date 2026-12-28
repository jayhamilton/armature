import { useEffect } from 'react';
import { BoardBanner } from '../board-banner/BoardBanner';
import { syncController } from '../board/sync-controller';
import { Menu } from '../menu/Menu';
import { themeService } from '../theme/theme.service';
import { Sidenav } from '../sidenav/Sidenav';
import './Home.css';

/** Ported from armature-ui's HomeComponent. */
export function Home() {
  useEffect(() => {
    void syncController.connect().then((connection) => {
      if (connection === 'signed-in') void themeService.follow(syncController.appearance());
    });
  }, []);

  return (
    <div className="home-root">
      <Menu />
      <BoardBanner />
      <div className="home-sidenav-wrapper">
        <Sidenav />
      </div>
    </div>
  );
}
