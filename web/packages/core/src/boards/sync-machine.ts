import { assign, fromPromise, setup } from "xstate";
import type { Problem } from "../problem/problem.js";
import type { BoardSync, FlushResult } from "./board-sync.js";

/**
 * The plan's *sync* machine (principle 6, "Offline is a state"): what a host shows as its sync status.
 *
 * - `idle`: everything here is on the server (or there is no server).
 * - `syncing`: a flush is running. Another change meanwhile flushes again when it ends.
 * - `offline`: the network is unreachable; changes wait and go on `ONLINE`.
 * - `conflict`: a board changed elsewhere; the host offers the problem's remedies, calls
 *   `BoardSync.reload` or `BoardSync.reapply`, and sends `RESOLVED`.
 * - `error`: the server refused a change for good; the same way out.
 *
 * @pattern State
 * @role Context
 * @principle Open/Closed: hosts react to states, never to how a flush ended
 */
export function createSyncMachine(sync: Pick<BoardSync, "flush">) {
  return setup({
    types: {
      context: {} as { problem: Problem | undefined; boardId: string | undefined; again: boolean },
      events: {} as { type: "CHANGED" } | { type: "ONLINE" } | { type: "OFFLINE" } | { type: "RESOLVED" },
    },
    actors: {
      flush: fromPromise<FlushResult>(() => sync.flush()),
    },
    actions: {
      remember: assign(({ event }) => {
        const output = (event as unknown as { output: FlushResult }).output;
        return "problem" in output ? { problem: output.problem, boardId: output.boardId } : {};
      }),
    },
    guards: {
      ended: ({ event }, status: FlushResult["status"]) => (event as unknown as { output: FlushResult }).output.status === status,
      again: ({ context }) => context.again,
    },
  }).createMachine({
    id: "sync",
    initial: "syncing",
    context: { problem: undefined, boardId: undefined, again: false },
    states: {
      idle: {
        on: { CHANGED: "syncing", ONLINE: "syncing", OFFLINE: "offline" },
      },
      syncing: {
        entry: assign({ again: false }),
        on: { CHANGED: { actions: assign({ again: true }) } },
        invoke: {
          src: "flush",
          onDone: [
            { guard: { type: "ended", params: "offline" }, target: "offline" },
            { guard: { type: "ended", params: "conflict" }, target: "conflict", actions: "remember" },
            { guard: { type: "ended", params: "failed" }, target: "error", actions: "remember" },
            { guard: "again", target: "syncing", reenter: true },
            { target: "idle", actions: assign({ problem: undefined, boardId: undefined }) },
          ],
          onError: { target: "error", actions: assign({ problem: undefined }) },
        },
      },
      offline: {
        on: { ONLINE: "syncing" },
      },
      conflict: {
        on: { RESOLVED: "syncing" },
      },
      error: {
        on: { RESOLVED: "syncing", ONLINE: "syncing" },
      },
    },
  });
}
