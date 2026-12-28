import { AppearanceClient } from "../theme/appearance-client.js";
import { AnswerClient } from "../agent/answer.js";
import { CapabilityClient } from "../capability/capability.js";
import { CompositionClient } from "../agent/board-composition.js";
import { BoardEventStream, type EventSourceLike } from "../data/board-event-stream.js";
import { DatasetClient } from "../data/datasets.js";
import { EndpointClient } from "../data/endpoints.js";
import { GadgetDataClient } from "../data/gadget-data.js";
import { ProblemError, type Problem } from "../problem/problem.js";
import { BoardApi } from "./board-api.js";
import { SharingClient } from "./sharing.js";
import { connectTo, sessionCredentials, SIGN_IN_PATH, type BackendConnection } from "./backend-session.js";
import type { HostBoardRepository } from "./host-board-repository.js";

/** What the controller needs of the repository. */
export type SyncedBoards = Pick<HostBoardRepository, "connect" | "flush" | "pull" | "onChange" | "onAnswered" | "reload" | "reapply" | "titleOf" | "serverIdOf">;
import { startSyncMachine, type SyncHandle, type SyncState, type SyncStatus } from "./sync-machine.js";

/** What a host's sync status indicator shows. */
export type SyncView =
  | { readonly kind: "standalone" | "signed-out" | "syncing" | "synced" | "offline" }
  | { readonly kind: "conflict" | "error"; readonly problem?: Problem; readonly boardId?: string };

/** What the browser gives the controller; a test gives stand ins. */
export interface HostEnvironment {
  /** Where `online`, `offline`, and `focus` arrive (`window`). */
  readonly events: Pick<EventTarget, "addEventListener">;
  /** The page's cookies (`document.cookie`), for the CSRF token. */
  readonly cookies: () => string;
  /** Leaves for another address (`location.assign`), to sign in. */
  readonly navigate: (url: string) => void;
  readonly fetch?: typeof fetch;
  /** Where the backend is; `""` behind the host's own proxy. */
  readonly baseUrl?: string;
  /** Opens a board's event stream (the browser's `EventSource` when not given). */
  readonly openEventSource?: (url: string) => EventSourceLike;
}

/** How each state of the sync machine reads in the indicator. */
const KINDS: Readonly<Record<SyncState, SyncView["kind"]>> = {
  idle: "synced",
  syncing: "syncing",
  offline: "offline",
  conflict: "conflict",
  error: "error",
  signedOut: "signed-out",
};

/**
 * Connects a host's boards to the backend once the person is signed in (INC-01d3, moved here from the
 * React host in INC-01d4a so every host shares it): finds out whether there is a backend and a session,
 * gives the repository the board API (session cookie plus CSRF header), runs the sync machine, pulls
 * on start, on focus, and on reconnect, and carries out the person's choice when a board is in
 * conflict. Standalone (no backend answers for boards) changes nothing: the boards stay in the browser.
 */
export class HostSync {
  private view: SyncView = { kind: "standalone" };
  private readonly listeners = new Set<(view: SyncView) => void>();
  private machine: SyncHandle | undefined;
  private starting: Promise<void> | undefined;
  private connection: BackendConnection = "standalone";
  private dataClient: GadgetDataClient | undefined;
  private eventStream: BoardEventStream | undefined;

  /**
   * @param boardsChanged called when boards changed somewhere else, so the host redraws them
   */
  constructor(
    private readonly repository: SyncedBoards,
    private readonly environment: HostEnvironment,
    private readonly boardsChanged: () => void,
  ) {}

  /** Calls the listener now and on every change of what the indicator shows. */
  subscribe(listener: (view: SyncView) => void): () => void {
    this.listeners.add(listener);
    listener(this.view);
    return () => this.listeners.delete(listener);
  }

  /** Looks for the backend and a session; starts syncing when both are there. */
  async connect(): Promise<BackendConnection> {
    this.connection = await connectTo(this.baseUrl, this.environment.fetch);
    if (this.connection === "signed-in") {
      await this.startSyncing();
    } else if (this.connection === "offline") {
      this.show({ kind: "offline" });
      this.environment.events.addEventListener("online", () => void this.connect(), { once: true });
    } else {
      this.show({ kind: this.connection });
    }
    return this.connection;
  }

  /** Leaves for the backend's sign in; the browser comes back to the host signed in. */
  signIn(): void {
    this.environment.navigate(this.baseUrl + SIGN_IN_PATH);
  }

  /** Ends the backend session, if there is one. The boards stay in this browser (decision 16). */
  async signOut(): Promise<void> {
    if (this.connection !== "signed-in") return;
    await this.fetch(`${this.baseUrl}/logout`, { method: "POST", headers: this.credentials.headers("POST"), credentials: "same-origin" }).catch(
      () => undefined,
    );
    this.machine?.send({ type: "SIGNED_OUT" });
    this.connection = "signed-out";
  }

  /** Whether this browser has a session with the backend; the assistant then acts as that person (INC-03d). */
  get signedIn(): boolean {
    return this.connection === "signed-in";
  }

  /** Where the backend is, for the host's own requests to it, such as the assistant's chat. */
  get backendUrl(): string {
    return this.baseUrl;
  }

  /** Headers for a request the host sends the backend itself: the CSRF token on a change. */
  headers(method: string): Record<string, string> {
    return this.credentials.headers(method);
  }

  /** Reads and acts on the assistant's board compositions with this session (INC-03d). */
  compositions(): CompositionClient {
    return new CompositionClient({ baseUrl: this.baseUrl, headers: (method) => this.headers(method), ...this.fetchOption });
  }

  /** Reads the assistant's answers and pins them with this session (INC-05c). */
  answers(): AnswerClient {
    return new AnswerClient({ baseUrl: this.baseUrl, headers: (method) => this.headers(method), ...this.fetchOption });
  }

  /** Reads what capabilities contribute and acts on them with this session (INC-06d). */
  capabilities(): CapabilityClient {
    return new CapabilityClient({ baseUrl: this.baseUrl, headers: (method) => this.headers(method), ...this.fetchOption });
  }

  /**
   * The session's options for a client the host builds itself (INC-07d), such as the MCP App
   * gadget client, so this class does not pull that client into every host's first bundle.
   */
  session(): { baseUrl: string; headers: (method: string) => Record<string, string>; fetch?: typeof fetch } {
    return { baseUrl: this.baseUrl, headers: (method) => this.headers(method), ...this.fetchOption };
  }

  /** Reads gadgets' data through their `arm:data` links with this session (INC-04). */
  gadgetData(): GadgetDataClient {
    this.dataClient ??= new GadgetDataClient({ baseUrl: this.baseUrl, headers: (method) => this.headers(method), ...this.fetchOption });
    return this.dataClient;
  }

  /** Lists a board's shares, shares it, and takes shares back, with this session (SPEC-SHARE-01). */
  sharing(): SharingClient {
    return new SharingClient(this.session());
  }

  /** Reads and sets the person's theme, with this session (SPEC-INC-17). */
  appearance(): AppearanceClient {
    return new AppearanceClient(this.session());
  }

  /** Lists, makes, changes, and previews the organization's datasets, with this session (INC-14b). */
  datasets(): DatasetClient {
    return new DatasetClient(this.session());
  }

  /** Lists, changes, and tests the endpoints gadgets can read, with this session (INC-14a). */
  endpoints(): EndpointClient {
    return new EndpointClient(this.session());
  }

  /** Follows open boards' events (INC-04c), one stream per board for the whole page. */
  boardEvents(): BoardEventStream {
    this.eventStream ??= new BoardEventStream({ baseUrl: this.baseUrl, ...(this.environment.openEventSource ? { open: this.environment.openEventSource } : {}) });
    return this.eventStream;
  }

  /** Brings in a change the host made outside the sync engine, such as an applied composition. */
  refresh(): Promise<void> {
    return this.connection === "signed-in" ? this.pull() : Promise.resolve();
  }

  /** The server's id for the board with this number on screen, when this browser has it (INC-05c). */
  boardIdOf(boardNumber: number): Promise<string | undefined> {
    return this.repository.serverIdOf(boardNumber);
  }

  /** The board's own title, for saying which board is in conflict. */
  titleOf(boardId: string): Promise<string | undefined> {
    return this.repository.titleOf(boardId);
  }

  /** Conflict or error: drop this browser's changes to the board and take the server's copy. */
  async reload(boardId: string): Promise<void> {
    await this.repository.reload(boardId);
    this.resolved();
  }

  /** Conflict: apply this browser's changes again on the server's copy, and send them. */
  async reapply(boardId: string): Promise<void> {
    await this.repository.reapply(boardId);
    this.resolved();
  }

  /** Once per page: a second connect (React's strict mode runs effects twice) finds it started. */
  private startSyncing(): Promise<void> {
    if (this.starting) {
      this.machine?.send({ type: "SIGNED_IN" });
      return this.starting;
    }
    this.starting = this.begin();
    return this.starting;
  }

  private async begin(): Promise<void> {
    await this.repository.connect(new BoardApi({ baseUrl: this.baseUrl, credentials: this.credentials, ...this.fetchOption }));
    this.machine = startSyncMachine({ flush: () => this.repository.flush() });
    this.machine.subscribe((status) => this.show(toView(status)));
    this.repository.onChange(() => this.machine?.send({ type: "CHANGED" }));
    this.repository.onAnswered(() => this.boardsChanged());
    const { events } = this.environment;
    events.addEventListener("online", () => {
      this.machine?.send({ type: "ONLINE" });
      void this.pull();
    });
    events.addEventListener("offline", () => this.machine?.send({ type: "OFFLINE" }));
    events.addEventListener("focus", () => void this.pull());
    await this.pull();
  }

  /** Brings in changes made elsewhere and redraws the boards when any arrived. */
  private async pull(): Promise<void> {
    try {
      if (await this.repository.pull()) {
        this.boardsChanged();
      }
    } catch (error) {
      if (error instanceof ProblemError && error.is("authentication-required")) {
        this.machine?.send({ type: "SIGNED_OUT" });
      }
      // Anything else (offline, a server error) is tried again at the next focus or reconnect.
    }
  }

  private resolved(): void {
    this.machine?.send({ type: "RESOLVED" });
    this.boardsChanged();
  }

  private show(view: SyncView): void {
    this.view = view;
    this.listeners.forEach((listener) => listener(view));
  }

  private get baseUrl(): string {
    return this.environment.baseUrl ?? "";
  }

  private get credentials() {
    return sessionCredentials(this.environment.cookies);
  }

  private get fetchOption() {
    return this.environment.fetch ? { fetch: this.environment.fetch } : {};
  }

  private fetch(url: string, init: RequestInit): Promise<Response> {
    return (this.environment.fetch ?? globalThis.fetch.bind(globalThis))(url, init);
  }
}

function toView(status: SyncStatus): SyncView {
  return { ...status, kind: KINDS[status.state] } as SyncView;
}
