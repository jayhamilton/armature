/**
 * JSON Patch (RFC 6902) on plain JSON, written in house like the backend's `JsonPatch` (ADR-0007).
 * The sync engine applies a change to the local copy with it, and sends the same operations to the
 * server, so both sides read one format.
 */

export type JsonValue = null | boolean | number | string | JsonValue[] | { [key: string]: JsonValue };

export type JsonPatchOperation =
  | { readonly op: "add" | "replace" | "test"; readonly path: string; readonly value: JsonValue }
  | { readonly op: "remove"; readonly path: string }
  | { readonly op: "move" | "copy"; readonly from: string; readonly path: string };

/** An operation that cannot be applied: its path does not exist, or a `test` failed. */
export class JsonPatchError extends Error {
  constructor(
    readonly operationIndex: number,
    message: string,
  ) {
    super(`operation ${operationIndex}: ${message}`);
    this.name = "JsonPatchError";
  }
}

/** Applies the operations in order and returns the result; `document` itself never changes. */
export function applyPatch<T extends JsonValue>(document: T, operations: readonly JsonPatchOperation[]): T {
  let result: JsonValue = structuredClone(document);
  operations.forEach((operation, index) => {
    try {
      result = applyOne(result, operation);
    } catch (error) {
      throw error instanceof JsonPatchError ? error : new JsonPatchError(index, (error as Error).message);
    }
  });
  return result as T;
}

function applyOne(document: JsonValue, operation: JsonPatchOperation): JsonValue {
  switch (operation.op) {
    case "add":
      return add(document, parsePointer(operation.path), structuredClone(operation.value));
    case "remove":
      return remove(document, parsePointer(operation.path));
    case "replace":
      get(document, parsePointer(operation.path));
      return add(remove(document, parsePointer(operation.path)), parsePointer(operation.path), structuredClone(operation.value));
    case "move": {
      if (operation.path.startsWith(operation.from + "/")) {
        throw new Error(`cannot move ${operation.from} into its own child ${operation.path}`);
      }
      const value = get(document, parsePointer(operation.from));
      return add(remove(document, parsePointer(operation.from)), parsePointer(operation.path), value);
    }
    case "copy":
      return add(document, parsePointer(operation.path), structuredClone(get(document, parsePointer(operation.from))));
    case "test":
      if (!deepEqual(get(document, parsePointer(operation.path)), operation.value)) {
        throw new Error(`test failed at ${operation.path}`);
      }
      return document;
  }
}

/** RFC 6901: `/a~1b/0` is the tokens `a/b` and `0`; `~1` is `/` and `~0` is `~`. */
export function parsePointer(pointer: string): string[] {
  if (pointer === "") {
    return [];
  }
  if (!pointer.startsWith("/")) {
    throw new Error(`"${pointer}" is not a JSON Pointer`);
  }
  return pointer.slice(1).split("/").map((token) => token.replaceAll("~1", "/").replaceAll("~0", "~"));
}

function get(document: JsonValue, tokens: readonly string[]): JsonValue {
  let node: JsonValue = document;
  for (const token of tokens) {
    if (Array.isArray(node)) {
      const index = arrayIndex(token, node.length - 1);
      node = node[index] as JsonValue;
    } else if (isObject(node) && Object.hasOwn(node, token)) {
      node = node[token] as JsonValue;
    } else {
      throw new Error(`no value at /${tokens.join("/")}`);
    }
  }
  return node;
}

function add(document: JsonValue, tokens: readonly string[], value: JsonValue): JsonValue {
  if (tokens.length === 0) {
    return value;
  }
  const parent = get(document, tokens.slice(0, -1));
  const last = tokens[tokens.length - 1] as string;
  if (Array.isArray(parent)) {
    parent.splice(last === "-" ? parent.length : arrayIndex(last, parent.length), 0, value);
  } else if (isObject(parent)) {
    parent[last] = value;
  } else {
    throw new Error(`cannot add to a ${typeof parent} at /${tokens.slice(0, -1).join("/")}`);
  }
  return document;
}

function remove(document: JsonValue, tokens: readonly string[]): JsonValue {
  if (tokens.length === 0) {
    throw new Error("cannot remove the whole document");
  }
  const parent = get(document, tokens.slice(0, -1));
  const last = tokens[tokens.length - 1] as string;
  if (Array.isArray(parent)) {
    parent.splice(arrayIndex(last, parent.length - 1), 1);
  } else if (isObject(parent) && Object.hasOwn(parent, last)) {
    delete parent[last];
  } else {
    throw new Error(`no value at /${tokens.join("/")}`);
  }
  return document;
}

function arrayIndex(token: string, max: number): number {
  if (!/^(0|[1-9][0-9]*)$/.test(token) || Number(token) > max) {
    throw new Error(`"${token}" is not an index from 0 to ${max}`);
  }
  return Number(token);
}

function isObject(value: JsonValue): value is { [key: string]: JsonValue } {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function deepEqual(a: JsonValue, b: JsonValue): boolean {
  if (Array.isArray(a) && Array.isArray(b)) {
    return a.length === b.length && a.every((item, index) => deepEqual(item, b[index] as JsonValue));
  }
  if (isObject(a) && isObject(b)) {
    const keys = Object.keys(a);
    return keys.length === Object.keys(b).length && keys.every((key) => Object.hasOwn(b, key) && deepEqual(a[key] as JsonValue, b[key] as JsonValue));
  }
  return a === b;
}
