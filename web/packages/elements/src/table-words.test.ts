import { test } from "node:test";
import assert from "node:assert/strict";
import { heading, isState, stateKind, stateText } from "./table-words.js";

test("a field name reads as a heading a person would write", () => {
  assert.equal(heading("name"), "Name");
  assert.equal(heading("unitPrice"), "Unit price");
  assert.equal(heading("unit_price"), "Unit price");
  assert.equal(heading("CPU load"), "CPU load");
  assert.equal(heading("Orders shipped"), "Orders shipped");
});

test("a column of raw one word states is drawn as labels, and names people typed are not", () => {
  const rows = [
    { name: "Web server 1", role: "Web", state: "running" },
    { name: "Web server 2", role: "Web", state: "removed" },
    { name: "Database server", role: "Database", state: "running" },
  ];
  assert.equal(isState("state", rows), true);
  assert.equal(isState("role", rows), false);
  assert.equal(isState("name", rows), false);
  assert.equal(isState("Status", [{ Status: "Running" }, { Status: "Stopped" }]), true);
  assert.equal(isState("phase", [{ phase: "draft" }, { phase: "live" }]), true);
  assert.equal(isState("phase", [{ phase: "a" }, { phase: "b" }, { phase: "c" }, { phase: "d" }].map((row) => ({ phase: `${row.phase}x` }))), false);
  assert.equal(isState("count", [{ count: 3 }]), false);
});

test("a state is good, bad, or neither, and starts with a capital", () => {
  assert.equal(stateKind("running"), "good");
  assert.equal(stateKind("Stopped"), "bad");
  assert.equal(stateKind("removed"), "");
  assert.equal(stateText("running"), "Running");
});
