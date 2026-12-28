import { Injectable } from '@angular/core';
import { combineLatest, Observable, switchMap } from 'rxjs';
import { buildAgentRequest, streamChat, type AgUiEvent, type ConversationMessage } from '@armature/core';
import { BoardService } from '../board/board.service';
import { SyncController } from '../board/sync-controller.service';
import { LibraryService } from '../library/library.service';

export type { AgentRequest, AgentUiPart, AgUiEvent } from '@armature/core';

@Injectable({ providedIn: 'root' })
export class AgentService {
  constructor(
    private boardService: BoardService,
    private libraryService: LibraryService,
    private syncController: SyncController
  ) {}

  /**
   * Streams the AG-UI events of one chat message, using the shared client in @armature/core.
   * Unsubscribing aborts the request.
   *
   * Since INC-03e the chat goes through `ng serve`'s proxy with the session and its CSRF header, as
   * the board resources do, so the assistant acts as the person signed in; someone not signed in can
   * still chat.
   */
  chatStream(message: string, earlier: readonly ConversationMessage[] = []): Observable<AgUiEvent> {
    return combineLatest([this.boardService.getLastSelectedBoard(), this.libraryService.getLibrary()]).pipe(
      switchMap(([board, library]) => {
        const request = buildAgentRequest(message, board, library, earlier);

        return new Observable<AgUiEvent>((subscriber) => {
          const abort = new AbortController();
          (async () => {
            for await (const event of streamChat(request, {
              baseUrl: this.syncController.sync.backendUrl,
              headers: () => this.syncController.sync.headers('POST'),
              signal: abort.signal,
            })) {
              subscriber.next(event);
            }
          })().then(
            () => subscriber.complete(),
            (err) => {
              if (!abort.signal.aborted) subscriber.error(err);
            }
          );
          return () => abort.abort();
        });
      })
    );
  }
}
