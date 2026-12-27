import type { HostSync } from "../boards/host-sync.js";
import type { HostGadget } from "../boards/host-boards.js";
import { ProblemError } from "../problem/problem.js";
import type { GadgetDataResource } from "./gadget-data.js";

/**
 * What a gadget's card shows for its data source (SPEC-INC-14, 14a).
 *
 * - `none`: it has no data source, so its typed in values are drawn.
 * - `loading`: nothing has arrived yet.
 * - `ready`: `resource` is current.
 * - `failed`: the last read failed, for the reason in `message`. `resource` is the last answer, if there was one.
 */
export type GadgetDataState =
  | { readonly status: "none" | "loading"; readonly resource?: undefined; readonly message?: undefined }
  | { readonly status: "ready"; readonly resource: GadgetDataResource; readonly message?: undefined }
  | { readonly status: "failed"; readonly resource?: GadgetDataResource; readonly message: string };

/** What following a gadget's data needs of {@link HostSync}. */
export type GadgetDataSync = Pick<HostSync, "signedIn" | "subscribe"> & {
  gadgetData(): Pick<ReturnType<HostSync["gadgetData"]>, "read">;
  boardEvents(): Pick<ReturnType<HostSync["boardEvents"]>, "follow">;
};

export interface FollowedGadgetData {
  /** Reads again now, as *Try again* does. */
  retry(): void;
  stop(): void;
}

/** How long to wait for a change this browser made to reach the server, in milliseconds between reads. */
const WAITS = [500, 1000, 2000, 4000, 8000];
/** How long a page may take to find its session before a gadget says there is none. */
const SESSION_WAIT = 3000;

const NO_SESSION = "Sign in to see this gadget's data.";
const NOT_THERE = "The server does not have this gadget's data source yet.";
const UNREACHABLE = "Armature's server could not be reached.";

/**
 * Follows a gadget's data for its card: reads it through the gadget's `arm:data` link, reads it again when the board's
 * event stream says it changed, and always says which of the {@link GadgetDataState} holds, so no host draws old or
 * made up values as if they were current.
 *
 * A gadget is drawn as soon as a person changes it, before the change reaches the server. Until the server's data comes
 * from the dataset the gadget names now, this waits instead of showing the previous one's data.
 */
export function followGadgetData(
  sync: GadgetDataSync,
  link: HostGadget["dataLink"],
  show: (state: GadgetDataState) => void,
): FollowedGadgetData {
  if (!link) {
    show({ status: "none" });
    return { retry: () => undefined, stop: () => undefined };
  }
  let stopped = false;
  let last: GadgetDataResource | undefined;
  let waits = 0;
  let reading = 0;
  let timer: ReturnType<typeof setTimeout> | undefined;
  let stopEvents: (() => void) | undefined;

  const fail = (message: string) => show({ status: "failed", message, ...(last ? { resource: last } : {}) });
  const later = (milliseconds: number, run: () => void) => {
    clearTimeout(timer);
    timer = setTimeout(run, milliseconds);
  };

  const read = async () => {
    clearTimeout(timer);
    const mine = ++reading;
    // Answers can overtake each other; only the newest read counts.
    const current = () => !stopped && mine === reading;
    try {
      const resource = await sync.gadgetData().read(link.href);
      if (!current()) return;
      const from = resource?.dataSource?.dataset?.id ?? resource?.dataSource?.endpoint?.id;
      if (resource && (link.sourceId === undefined || from === undefined || from === link.sourceId)) {
        waits = 0;
        last = resource;
        show({ status: "ready", resource });
      } else if (waits < WAITS.length) {
        later(WAITS[waits++]!, () => void read());
      } else {
        fail(NOT_THERE);
      }
    } catch (error) {
      if (current()) fail(error instanceof ProblemError ? error.message : UNREACHABLE);
    }
  };

  const start = () => {
    if (stopEvents || stopped || !sync.signedIn) return;
    stopEvents = sync.boardEvents().follow(link.boardId, (event) => {
      if (event.type === "reset" || (event.type === "gadget-data-changed" && event.dataHref === link.href)) void read();
    });
    void read();
  };

  show({ status: "loading" });
  later(SESSION_WAIT, () => fail(NO_SESSION));
  // The page finds its session after it draws the boards, so this starts when the session is there.
  const stopWatching = sync.subscribe((view) => {
    if (view.kind === "signed-out" && !stopEvents) {
      clearTimeout(timer);
      fail(NO_SESSION);
    }
    start();
  });

  return {
    retry: () => {
      waits = 0;
      if (stopEvents) void read();
      else start();
    },
    stop: () => {
      stopped = true;
      clearTimeout(timer);
      stopWatching();
      stopEvents?.();
    },
  };
}
