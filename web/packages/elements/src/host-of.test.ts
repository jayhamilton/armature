import { test } from "node:test";
import assert from "node:assert/strict";
import { hostOf } from "./host-of.js";

test("the host of an address is its name, however the address is written", () => {
  assert.equal(hostOf(" https://API.Example.com:8443/v2?x=1 "), "api.example.com");
  assert.equal(hostOf("http://münchen.example/"), "xn--mnchen-3ya.example");
});

test("Armature's own addresses, other schemes, and unfinished ones have none", () => {
  for (const address of ["", "/demo/devices", "https://", "https://api", "api.example.com", "ftp://api.example.com"]) {
    assert.equal(hostOf(address), undefined, address);
  }
});
