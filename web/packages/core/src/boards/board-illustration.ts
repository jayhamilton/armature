/**
 * The picture beside a board's heading (SPEC-INC-21, 21d). A board can have one of the built in illustrations every host
 * serves (`assets/images/illustrations/<id>.svg`), none, or, until someone chooses, one picked for it: the same board
 * gets the same picture in every host and on every device, from what the server calls it.
 */

/** Every built in illustration, as the backend's `BoardDetails` accepts them; `none` is no picture. */
export const BOARD_ILLUSTRATIONS = [
  "empty-state",
  "no-data",
  "in-progress",
  "celebration",
  "team",
  "collaboration",
  "server-down",
  "analytics",
  "notifications",
  "search",
  "settings",
  "security",
] as const;

/** No picture beside the heading. */
export const NO_ILLUSTRATION = "none";

/**
 * The ones a board is given until someone chooses: the pictures both hosts ship (the others are added by whoever runs
 * Armature), each of people at work, none that says something is wrong.
 */
export const PICKED_ILLUSTRATIONS = ["analytics", "team", "in-progress", "search"] as const;

/** A small, steady number for a text, so a board keeps its pick. */
function hashOf(text: string): number {
  let hash = 0;
  for (const character of text) hash = (hash * 31 + character.charCodeAt(0)) >>> 0;
  return hash;
}

/**
 * The illustration to show beside a board's heading, or undefined for none: the one chosen for it, or, when none was
 * chosen, one picked by its address on the server (its title for a board no server has seen).
 */
export function boardIllustration(board: { readonly href?: string; readonly title: string; readonly illustration?: string }): string | undefined {
  const chosen = board.illustration;
  if (chosen === NO_ILLUSTRATION) return undefined;
  if (chosen && (BOARD_ILLUSTRATIONS as readonly string[]).includes(chosen)) return chosen;
  return PICKED_ILLUSTRATIONS[hashOf(board.href ?? board.title) % PICKED_ILLUSTRATIONS.length];
}
