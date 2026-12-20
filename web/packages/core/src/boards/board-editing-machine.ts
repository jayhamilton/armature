import { assign, createActor, setup } from "xstate";
import type { BoardAction } from "./board-actions.js";

/**
 * The plan's *board editing* machine (SPEC-INC-02, 02c1 scope 4): whether a person can change the board
 * on screen, decided from the actions its links offer, never from its state name.
 *
 * - `editable.open`: the links offer `configure`; gadgets can be dragged, configured, and removed.
 * - `editable.guarded`: the same, with the host's "lock while I look" toggle on; nothing moves until
 *   it is turned off. Only this screen is affected, the board is not.
 * - `readOnly`: the links offer no `configure` (a locked or archived board, or a Viewer).
 * - `transitioning`: a transition was fired; nothing can change until the server's answer brings the
 *   board's new links, or the change fails.
 *
 * @pattern State
 * @role Context
 * @principle Open/Closed: hosts react to states, never to what the board's state is called
 */
export function createBoardEditingMachine(initial: ReadonlySet<BoardAction>) {
  return setup({
    types: {
      context: {} as { actions: ReadonlySet<BoardAction>; guarded: boolean },
      events: {} as
        | { type: "ACTIONS"; actions: ReadonlySet<BoardAction> }
        | { type: "GUARD" }
        | { type: "UNGUARD" }
        | { type: "TRANSITION" }
        | { type: "FAILED" },
    },
    actions: {
      take: assign(({ event }) => ({ actions: (event as { actions: ReadonlySet<BoardAction> }).actions })),
      guard: assign({ guarded: true }),
      unguard: assign({ guarded: false }),
    },
    guards: {
      configurable: ({ context }) => context.actions.has("configure"),
      guarded: ({ context }) => context.guarded,
      answered: ({ event }) => (event as { actions: ReadonlySet<BoardAction> }).actions.size > 0,
    },
  }).createMachine({
    id: "boardEditing",
    initial: "deciding",
    context: { actions: initial, guarded: false },
    // The toggle belongs to this screen, not the board: it is remembered in every state.
    on: { GUARD: { actions: "guard" }, UNGUARD: { actions: "unguard" } },
    states: {
      deciding: {
        always: [{ guard: "configurable", target: "editable" }, { target: "readOnly" }],
      },
      editable: {
        initial: "choosing",
        on: {
          ACTIONS: { target: "deciding", actions: "take" },
          TRANSITION: "transitioning",
        },
        states: {
          choosing: { always: [{ guard: "guarded", target: "guarded" }, { target: "open" }] },
          open: { on: { GUARD: { target: "guarded", actions: "guard" } } },
          guarded: { on: { UNGUARD: { target: "open", actions: "unguard" } } },
        },
      },
      readOnly: {
        on: {
          ACTIONS: { target: "deciding", actions: "take" },
          TRANSITION: "transitioning",
        },
      },
      transitioning: {
        on: {
          // The local copy offers nothing until the server answers (decision 14), so an empty set is
          // the change waiting, and the next one with actions is the answer.
          ACTIONS: { guard: "answered", target: "deciding", actions: "take" },
          FAILED: "deciding",
        },
      },
    },
  });
}

/** The board editing machine's states, as a host shows them. */
export type BoardEditingState = "open" | "guarded" | "readOnly" | "transitioning";

export interface BoardEditingView {
  readonly state: BoardEditingState;
  /** True only in `open`: the person may drag, configure, add, and remove gadgets now. */
  readonly canChange: boolean;
  /** The actions the board's links offer, for the host's toolbar. */
  readonly actions: ReadonlySet<BoardAction>;
}

export type BoardEditingEvent =
  | { type: "ACTIONS"; actions: ReadonlySet<BoardAction> }
  | { type: "GUARD" | "UNGUARD" | "TRANSITION" | "FAILED" };

/** A running board editing machine, without XState's types, so a host needs no dependency of its own. */
export interface BoardEditingHandle {
  send(event: BoardEditingEvent): void;
  view(): BoardEditingView;
  /** Calls the listener now and on every change; returns how to stop listening. */
  subscribe(listener: (view: BoardEditingView) => void): () => void;
  stop(): void;
}

/** Starts the machine with the board's current actions; the host sends `ACTIONS` whenever they change. */
export function startBoardEditing(actions: ReadonlySet<BoardAction>): BoardEditingHandle {
  const actor = createActor(createBoardEditingMachine(actions)).start();
  const view = (): BoardEditingView => {
    const snapshot = actor.getSnapshot();
    const value = snapshot.value;
    const state: BoardEditingState = typeof value === "object" ? ((value as { editable: "open" | "guarded" }).editable) : (value as BoardEditingState);
    return { state, canChange: state === "open", actions: snapshot.context.actions };
  };
  return {
    send: (event) => actor.send(event as never),
    view,
    subscribe(listener) {
      let last = view();
      listener(last);
      // XState reports every event; a host hears only when what it shows would change.
      const subscription = actor.subscribe(() => {
        const next = view();
        if (next.state !== last.state || next.actions !== last.actions) {
          last = next;
          listener(next);
        }
      });
      return () => subscription.unsubscribe();
    },
    stop: () => actor.stop(),
  };
}
