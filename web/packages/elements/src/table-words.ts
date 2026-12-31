/**
 * How a table's raw data reads as words a person would write (SPEC-INC-21): headings from field names, and which columns
 * hold states, such as running and removed, that the table draws as small colored labels.
 */

/**
 * A field name as a heading a person would write (SPEC-INC-21): `unitPrice` and `unit_price` as "Unit price". Letters in
 * capitals stay so, as in "CPU load"; a heading already written for people is left as it reads.
 */
export function heading(column: string): string {
  const words = column
    .replace(/([a-z0-9])([A-Z])/g, "$1 $2")
    .replace(/[_-]+/g, " ")
    .trim()
    .split(/\s+/)
    .map((word) => (word.length > 1 && word === word.toUpperCase() ? word : word.toLowerCase()));
  const joined = words.join(" ");
  return joined.charAt(0).toUpperCase() + joined.slice(1);
}

/** States that are well, and states that are not. */
const GOOD = new Set(["running", "active", "up", "ok", "good", "healthy", "online", "on", "open", "done", "passed"]);
const BAD = new Set(["down", "failed", "error", "stopped", "offline", "critical", "blocked"]);

/**
 * Whether a column holds states, such as running and removed, drawn as small colored labels (SPEC-INC-21): a column named
 * state, status, or health of single words, or one of at most three different lower case words. A name a person typed,
 * such as "Web", is not a state.
 */
export function isState(column: string, rows: readonly Record<string, unknown>[]): boolean {
  const values = rows.map((row) => row[column]).filter((value) => value != null);
  if (values.length === 0 || !values.every((value) => typeof value === "string" && /^[a-z]{2,12}$/i.test(value))) return false;
  // A named state column, or plain lower case words (a raw value, not a name a person typed such as "Web").
  return /^(state|status|health)$/i.test(column) || (new Set(values).size <= 3 && values.every((value) => /^[a-z]+$/.test(value as string)));
}

/** Whether a state is well (the good status color), not well (the bad one), or neither (quiet). */
export function stateKind(value: string): "good" | "bad" | "" {
  const word = value.toLowerCase();
  return GOOD.has(word) ? "good" : BAD.has(word) ? "bad" : "";
}

/** A state as a label shows it: first letter capital. */
export function stateText(value: string): string {
  return value.charAt(0).toUpperCase() + value.slice(1);
}
