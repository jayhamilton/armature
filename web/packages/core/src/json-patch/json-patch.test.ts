import assert from "node:assert/strict";
import { describe, it } from "node:test";

import { applyPatch, JsonPatchError, parsePointer, type JsonValue } from "./json-patch.js";

/** RFC 6902, Appendix A: the RFC's own examples. */
describe("applyPatch (RFC 6902 appendix A)", () => {
  it("A.1 adds an object member", () => {
    assert.deepEqual(applyPatch({ foo: "bar" }, [{ op: "add", path: "/baz", value: "qux" }]), { baz: "qux", foo: "bar" });
  });

  it("A.2 adds an array element", () => {
    assert.deepEqual(applyPatch({ foo: ["bar", "baz"] }, [{ op: "add", path: "/foo/1", value: "qux" }]), {
      foo: ["bar", "qux", "baz"],
    });
  });

  it("A.3 removes an object member", () => {
    assert.deepEqual(applyPatch({ baz: "qux", foo: "bar" }, [{ op: "remove", path: "/baz" }]), { foo: "bar" });
  });

  it("A.4 removes an array element", () => {
    assert.deepEqual(applyPatch({ foo: ["bar", "qux", "baz"] }, [{ op: "remove", path: "/foo/1" }]), { foo: ["bar", "baz"] });
  });

  it("A.5 replaces a value", () => {
    assert.deepEqual(applyPatch({ baz: "qux", foo: "bar" }, [{ op: "replace", path: "/baz", value: "boo" }]), {
      baz: "boo",
      foo: "bar",
    });
  });

  it("A.6 moves a value", () => {
    const document = { foo: { bar: "baz", waldo: "fred" }, qux: { corge: "grault" } };
    assert.deepEqual(applyPatch(document, [{ op: "move", from: "/foo/waldo", path: "/qux/thud" }]), {
      foo: { bar: "baz" },
      qux: { corge: "grault", thud: "fred" },
    });
  });

  it("A.7 moves an array element", () => {
    assert.deepEqual(applyPatch({ foo: ["all", "grass", "cows", "eat"] }, [{ op: "move", from: "/foo/1", path: "/foo/3" }]), {
      foo: ["all", "cows", "eat", "grass"],
    });
  });

  it("A.8 and A.9 test a value, and fail when it differs", () => {
    const document = { baz: "qux", foo: ["a", 2, "c"] };
    assert.deepEqual(
      applyPatch(document, [
        { op: "test", path: "/baz", value: "qux" },
        { op: "test", path: "/foo/1", value: 2 },
      ]),
      document,
    );
    assert.throws(() => applyPatch({ baz: "qux" }, [{ op: "test", path: "/baz", value: "bar" }]), JsonPatchError);
  });

  it("A.10 adds a nested member object", () => {
    assert.deepEqual(applyPatch({ foo: "bar" }, [{ op: "add", path: "/child", value: { grandchild: {} } }]), {
      foo: "bar",
      child: { grandchild: {} },
    });
  });

  it("A.12 refuses to add to a member that does not exist", () => {
    assert.throws(() => applyPatch({ foo: "bar" }, [{ op: "add", path: "/baz/bat", value: "qux" }]), /operation 0/);
  });

  it("A.14 reads ~0 and ~1 in pointers", () => {
    assert.deepEqual(parsePointer("/a~1b/m~0n"), ["a/b", "m~n"]);
    assert.deepEqual(applyPatch({ "/": 9, "~1": 10 } as JsonValue, [{ op: "test", path: "/~01", value: 10 }]), { "/": 9, "~1": 10 });
  });

  it("A.16 adds an array value with -", () => {
    assert.deepEqual(applyPatch({ foo: ["bar"] }, [{ op: "add", path: "/foo/-", value: ["abc", "def"] }]), {
      foo: ["bar", ["abc", "def"]],
    });
  });

  it("copies a value, and never changes the document it was given", () => {
    const document = { a: { b: 1 } };
    const result = applyPatch(document, [{ op: "copy", from: "/a", path: "/c" }]);
    assert.deepEqual(result, { a: { b: 1 }, c: { b: 1 } });
    assert.deepEqual(document, { a: { b: 1 } });
  });
});
