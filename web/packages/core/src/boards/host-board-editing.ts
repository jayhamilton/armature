import { boardActions, type BoardAction, type Transition } from "./board-actions.js";
import { startBoardEditing, type BoardEditingHandle, type BoardEditingView } from "./board-editing-machine.js";
import type { HostBoardRepository } from "./host-board-repository.js";

export type EditableBoards = Pick<HostBoardRepository, "actionsOf" | "transition">;

/** What a host's screens show about the board on screen: the editing machine's view and the board's state. */
export interface HostEditingView extends BoardEditingView {
  /** `DRAFT`, `PUBLISHED`, `LOCKED`, or `ARCHIVED` once a server has answered; undefined before. */
  readonly boardState: string | undefined;
  /** True while this screen's "pause editing" toggle is on. */
  readonly paused: boolean;
}

/**
 * The board editing machine for the board on screen (SPEC-INC-02, 02c2), shared by every host: it
 * follows the board the host shows, reads its actions from its links, fires transitions, and keeps the
 * screen's "pause editing" toggle across boards. Hosts wrap it in their own idiom and render only what
 * `view().actions` offers and what `view().canChange` allows.
 */
export class HostBoardEditing {
  private handle: BoardEditingHandle;
  private stop: () => void = () => undefined;
  private boardId: number | undefined;
  private boardState: string | undefined;
  private paused = false;
  private readonly listeners = new Set<(view: HostEditingView) => void>();

  constructor(private readonly boards: EditableBoards) {
    this.handle = this.start(boardActions({}));
  }

  view(): HostEditingView {
    return { ...this.handle.view(), boardState: this.boardState, paused: this.paused };
  }

  /** Calls the listener now and on every change; returns how to stop listening. */
  subscribe(listener: (view: HostEditingView) => void): () => void {
    this.listeners.add(listener);
    listener(this.view());
    return () => this.listeners.delete(listener);
  }

  /** The host shows this board now: its actions decide what the screen offers. */
  async show(boardId: number): Promise<void> {
    if (boardId !== this.boardId) {
      this.boardId = boardId;
      this.boardState = undefined;
      this.stop();
      this.handle = this.start(new Set<BoardAction>());
    }
    await this.refresh();
  }

  /** Reads the board's actions again, for example after the server answered or a pull brought news. */
  async refresh(): Promise<void> {
    const boardId = this.boardId;
    if (boardId === undefined) return;
    const { state, actions } = await this.boards.actionsOf(boardId);
    if (boardId !== this.boardId) return;
    this.boardState = state;
    this.handle.send({ type: "ACTIONS", actions });
    this.announce();
  }

  /** Turns this screen's "pause editing" toggle on or off; the board itself does not change. */
  togglePause(): void {
    this.paused = !this.paused;
    this.handle.send({ type: this.paused ? "GUARD" : "UNGUARD" });
    this.announce();
  }

  /** Fires a transition the board's links offer; the screen offers nothing until the server answers. */
  async fire(transition: Transition): Promise<void> {
    if (this.boardId === undefined) return;
    this.handle.send({ type: "TRANSITION" });
    try {
      await this.boards.transition(this.boardId, transition);
    } catch (error) {
      this.handle.send({ type: "FAILED" });
      throw error;
    } finally {
      await this.refresh();
    }
  }

  /** The sync stopped on a refused or conflicting change: stop waiting for the server's answer. */
  failed(): void {
    this.handle.send({ type: "FAILED" });
  }

  private start(actions: ReadonlySet<BoardAction>): BoardEditingHandle {
    const handle = startBoardEditing(actions);
    if (this.paused) handle.send({ type: "GUARD" });
    const unsubscribe = handle.subscribe(() => this.announce());
    this.stop = () => {
      unsubscribe();
      handle.stop();
    };
    return handle;
  }

  private announce(): void {
    // The first call comes from start(), before the handle is assigned.
    if (!this.handle) return;
    const view = this.view();
    this.listeners.forEach((listener) => listener(view));
  }
}
