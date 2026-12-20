import { ApplicationConfig, provideZonelessChangeDetection } from '@angular/core';
import { HTTP_INTERCEPTORS, provideHttpClient, withInterceptorsFromDi, withXhr } from '@angular/common/http';
import { provideAnimations } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';

import { routes } from './app.routes';
import { TokenInterceptor } from './app.interceptor';
import { BOARD_REPOSITORY } from './board/board-repository.model';
import { SyncedBoardRepository } from './board/synced-board.repository';

export const appConfig: ApplicationConfig = {
  providers: [
    provideZonelessChangeDetection(),
    provideRouter(routes),
    provideAnimations(),
    provideHttpClient(withXhr(), withInterceptorsFromDi()),
    { provide: HTTP_INTERCEPTORS, useClass: TokenInterceptor, multi: true },
    // Boards on core's local first engine, synced with the backend once
    // signed in (INC-01d4b). Another IBoardRepository can replace it here
    // without BoardService or any component changing.
    { provide: BOARD_REPOSITORY, useExisting: SyncedBoardRepository },
  ],
};
