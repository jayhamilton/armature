import {
  BoardApi,
  connectTo,
  ProblemError,
  sessionCredentials,
  SIGN_IN_PATH,
  startSyncMachine,
  type BackendConnection,
  type Problem,
  type SyncHandle,
  type SyncState,
  type SyncStatus,
} from '@armature/core';
import { BehaviorSubject, type Observable } from 'rxjs';
import { eventService } from '../eventservice/event.service';
import { boardRepository } from './synced-board.repository';

/** What the sync status indicator shows. */
export type SyncView =
  | { readonly kind: 'standalone' | 'signed-out' | 'syncing' | 'synced' | 'offline' }
  | { readonly kind: 'conflict' | 'error'; readonly problem?: Problem; readonly boardId?: string };

/**
 * Connects the boards to the backend once the person is signed in (INC-01d3): finds out whether there
 * is a backend and a session, gives the repository the board API (session cookie plus CSRF header,
 * through the dev server's proxy), runs core's sync machine, pulls on start, on focus and on
 * reconnect, and carries out the person's choice when a board is in conflict.
 *
 * Standalone (no backend answers for boards) changes nothing: the boards stay in this browser.
 */
class SyncController {
  private readonly view = new BehaviorSubject<SyncView>({ kind: 'standalone' });
  readonly view$: Observable<SyncView> = this.view.asObservable();
  private machine: SyncHandle | undefined;
  private starting: Promise<void> | undefined;
  private connection: BackendConnection = 'standalone';

  /** Looks for the backend and a session; starts syncing when both are there. */
  async connect(): Promise<BackendConnection> {
    this.connection = await connectTo('');
    if (this.connection === 'signed-in') {
      await this.startSyncing();
    } else if (this.connection === 'offline') {
      this.view.next({ kind: 'offline' });
      window.addEventListener('online', () => void this.connect(), { once: true });
    } else {
      this.view.next({ kind: this.connection });
    }
    return this.connection;
  }

  /** Leaves for the backend's sign in; the browser comes back to the host signed in. */
  signIn(): void {
    window.location.assign(SIGN_IN_PATH);
  }

  /** Ends the backend session, if there is one. The boards stay in this browser. */
  async signOut(): Promise<void> {
    if (this.connection !== 'signed-in') return;
    await fetch('/logout', { method: 'POST', headers: credentials.headers('POST'), credentials: 'same-origin' }).catch(() => undefined);
    this.machine?.send({ type: 'SIGNED_OUT' });
    this.connection = 'signed-out';
  }

  /** The board's own title, for saying which board is in conflict. */
  titleOf(boardId: string): Promise<string | undefined> {
    return boardRepository.titleOf(boardId);
  }

  /** Conflict or error: drop this browser's changes to the board and take the server's copy. */
  async reload(boardId: string): Promise<void> {
    await boardRepository.reload(boardId);
    this.resolved();
  }

  /** Conflict: apply this browser's changes again on the server's copy, and send them. */
  async reapply(boardId: string): Promise<void> {
    await boardRepository.reapply(boardId);
    this.resolved();
  }

  /** Once per page: a second connect (React's strict mode runs effects twice) finds it started. */
  private startSyncing(): Promise<void> {
    if (this.starting) {
      this.machine?.send({ type: 'SIGNED_IN' });
      return this.starting;
    }
    this.starting = this.begin();
    return this.starting;
  }

  private async begin(): Promise<void> {
    await boardRepository.connect(new BoardApi({ baseUrl: '', credentials }));
    this.machine = startSyncMachine({ flush: () => boardRepository.flush() });
    this.machine.subscribe((status) => this.view.next(toView(status)));
    boardRepository.onChange(() => this.machine?.send({ type: 'CHANGED' }));
    window.addEventListener('online', () => {
      this.machine?.send({ type: 'ONLINE' });
      void this.pull();
    });
    window.addEventListener('offline', () => this.machine?.send({ type: 'OFFLINE' }));
    window.addEventListener('focus', () => void this.pull());
    await this.pull();
  }

  /** Brings in changes made elsewhere and redraws the boards when any arrived. */
  private async pull(): Promise<void> {
    try {
      if (await boardRepository.pull()) {
        eventService.emitBoardsChangedElsewhereEvent();
      }
    } catch (error) {
      if (error instanceof ProblemError && error.is('authentication-required')) {
        this.machine?.send({ type: 'SIGNED_OUT' });
      }
      // Anything else (offline, a server error) is tried again at the next focus or reconnect.
    }
  }

  private resolved(): void {
    this.machine?.send({ type: 'RESOLVED' });
    eventService.emitBoardsChangedElsewhereEvent();
  }
}

const credentials = sessionCredentials(() => document.cookie);

/** How each state of core's sync machine reads in the indicator. */
const KINDS: Readonly<Record<SyncState, SyncView['kind']>> = {
  idle: 'synced',
  syncing: 'syncing',
  offline: 'offline',
  conflict: 'conflict',
  error: 'error',
  signedOut: 'signed-out',
};

function toView(status: SyncStatus): SyncView {
  return { ...status, kind: KINDS[status.state] } as SyncView;
}

export const syncController = new SyncController();
