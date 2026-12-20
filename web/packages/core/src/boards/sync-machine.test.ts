import assert from "node:assert/strict";
import { describe, it } from "node:test";

import { createActor, waitFor } from "xstate";

import { PROBLEM_TYPE_BASE } from "../problem/problem.js";
import type { FlushResult } from "./board-sync.js";
import { createSyncMachine, startSyncMachine, type SyncHandle, type SyncState } from "./sync-machine.js";

/** A sync engine whose flushes end as scripted. */
function scripted(...results: FlushResult[]) {
  let calls = 0;
  return {
    flush: async () => results[Math.min(calls++, results.length - 1)]!,
    calls: () => calls,
  };
}

const conflict: FlushResult = {
  status: "conflict",
  boardId: "b1",
  problem: { type: PROBLEM_TYPE_BASE + "board-version-conflict", title: "The board changed", status: 412 },
};

describe("sync machine", () => {
  it("starts by syncing and rests in idle", async () => {
    const actor = createActor(createSyncMachine(scripted({ status: "synced" }))).start();
    await waitFor(actor, (state) => state.matches("idle"));
  });

  it("waits offline until the network is back, then syncs", async () => {
    const sync = scripted({ status: "offline" }, { status: "synced" });
    const actor = createActor(createSyncMachine(sync)).start();
    await waitFor(actor, (state) => state.matches("offline"));
    actor.send({ type: "CHANGED" });
    assert.ok(actor.getSnapshot().matches("offline"));
    actor.send({ type: "ONLINE" });
    await waitFor(actor, (state) => state.matches("idle"));
    assert.equal(sync.calls(), 2);
  });

  it("holds a conflict with its problem until it is resolved", async () => {
    const actor = createActor(createSyncMachine(scripted(conflict, { status: "synced" }))).start();
    const waiting = await waitFor(actor, (state) => state.matches("conflict"));
    assert.equal(waiting.context.boardId, "b1");
    assert.equal(waiting.context.problem?.status, 412);
    actor.send({ type: "RESOLVED" });
    const done = await waitFor(actor, (state) => state.matches("idle"));
    assert.equal(done.context.problem, undefined);
  });

  it("flushes again when a change arrives during a flush", async () => {
    const sync = scripted({ status: "synced" });
    const actor = createActor(createSyncMachine(sync)).start();
    actor.send({ type: "CHANGED" });
    await waitFor(actor, (state) => state.matches("idle"));
    assert.equal(sync.calls(), 2);
  });

  it("shows a refused change, or a failure it did not expect, as an error", async () => {
    const failed: FlushResult = { ...conflict, status: "failed" };
    const actor = createActor(createSyncMachine(scripted(failed))).start();
    await waitFor(actor, (state) => state.matches("error"));
    const broken = createActor(createSyncMachine({ flush: async () => Promise.reject(new Error("bug")) })).start();
    await waitFor(broken, (state) => state.matches("error"));
  });

  it("waits signed out until the person signs in again, wherever it was", async () => {
    const sync = scripted({ status: "signed-out" }, { status: "synced" }, conflict);
    const actor = createActor(createSyncMachine(sync)).start();
    await waitFor(actor, (state) => state.matches("signedOut"));
    actor.send({ type: "CHANGED" });
    assert.ok(actor.getSnapshot().matches("signedOut"));
    actor.send({ type: "SIGNED_IN" });
    await waitFor(actor, (state) => state.matches("idle"));
    actor.send({ type: "SIGNED_OUT" });
    assert.ok(actor.getSnapshot().matches("signedOut"));
  });

  it("is started for a host, which sees each state and its problem without XState", async () => {
    const handle = startSyncMachine(scripted(conflict, { status: "synced" }));
    const seen: string[] = [];
    const stop = handle.subscribe((status) => seen.push(status.state));
    await until(handle, "conflict");
    assert.equal(handle.status().boardId, "b1");
    handle.send({ type: "RESOLVED" });
    await until(handle, "idle");
    stop();
    handle.stop();
    assert.deepEqual(seen.filter((state, index) => seen.indexOf(state) === index), ["syncing", "conflict", "idle"]);
  });
});

/** Resolves when the handle reaches the state, as a host's listener would see it. */
function until(handle: SyncHandle, state: SyncState): Promise<void> {
  return new Promise((resolve) => {
    const stop = handle.subscribe((status) => {
      if (status.state === state) {
        queueMicrotask(() => stop());
        resolve();
      }
    });
  });
}
