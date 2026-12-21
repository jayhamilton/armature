import { createActor, setup } from "xstate";
import type { AgUiEvent } from "./ag-ui.js";

/**
 * The plan's *assistant run* machine (SPEC-INC-03, 03d): where one chat turn stands, so every host shows
 * the same thing at the same moment.
 *
 * - `idle`: nothing asked, or the last reply is complete.
 * - `waiting`: a message was sent and the backend has not answered yet.
 * - `thinking`: the run started, and the model is choosing tools or reasoning; nothing to show yet.
 * - `replying`: the reply's text is arriving.
 * - `failed`: the run could not be reached or ended in an error; the next message starts over.
 *
 * @pattern State
 * @role Context
 * @principle Open/Closed: hosts react to states, never to the AG-UI events themselves
 */
export function createAssistantRunMachine() {
  return setup({
    types: {
      events: {} as
        | { type: "SEND" }
        | { type: "STARTED" }
        | { type: "TEXT" }
        | { type: "FINISHED" }
        | { type: "FAILED" },
    },
  }).createMachine({
    id: "assistantRun",
    initial: "idle",
    states: {
      idle: { on: { SEND: "waiting" } },
      waiting: { on: { STARTED: "thinking", TEXT: "replying", FINISHED: "idle", FAILED: "failed" } },
      thinking: { on: { TEXT: "replying", FINISHED: "idle", FAILED: "failed" } },
      replying: { on: { FINISHED: "idle", FAILED: "failed" } },
      failed: { on: { SEND: "waiting" } },
    },
  });
}

/** The assistant run machine's states, as a host shows them. */
export type AssistantRunState = "idle" | "waiting" | "thinking" | "replying" | "failed";

/** What a host's panel needs to know about the current turn. */
export interface AssistantRunView {
  readonly state: AssistantRunState;
  /** A message is on its way and no text has arrived yet: show the typing indicator. */
  readonly busy: boolean;
  /** The model is working before its first word: say that a pause is expected. */
  readonly thinking: boolean;
}

/** A running assistant run machine, for hosts that do not use XState themselves. */
export interface AssistantRunHandle {
  /** A message was sent. */
  send(): void;
  /** An AG-UI event of the turn arrived. */
  receive(event: AgUiEvent): void;
  /** The request failed before or during the stream. */
  fail(): void;
  /** Where the run is now. */
  view(): AssistantRunView;
  subscribe(listener: (view: AssistantRunView) => void): () => void;
  stop(): void;
}

const MACHINE_EVENTS: Partial<Record<AgUiEvent["type"], "STARTED" | "TEXT" | "FINISHED" | "FAILED">> = {
  RUN_STARTED: "STARTED",
  TEXT_MESSAGE_START: "TEXT",
  RUN_FINISHED: "FINISHED",
  RUN_ERROR: "FAILED",
};

export function startAssistantRun(): AssistantRunHandle {
  const actor = createActor(createAssistantRunMachine()).start();
  const view = (): AssistantRunView => {
    const state = actor.getSnapshot().value as AssistantRunState;
    return { state, busy: state === "waiting" || state === "thinking", thinking: state === "thinking" };
  };
  return {
    send: () => actor.send({ type: "SEND" }),
    receive: (event) => {
      const type = MACHINE_EVENTS[event.type];
      if (type) actor.send({ type });
    },
    fail: () => actor.send({ type: "FAILED" }),
    view,
    subscribe: (listener) => {
      listener(view());
      const subscription = actor.subscribe(() => listener(view()));
      return () => subscription.unsubscribe();
    },
    stop: () => actor.stop(),
  };
}
