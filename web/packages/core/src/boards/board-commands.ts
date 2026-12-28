import type { Transition } from "./board-actions.js";
import type { HostEditingView } from "./host-board-editing.js";

/** Something the board bar offers to do with the board on screen (INC-11c). */
export interface BoardCommand {
  readonly name: Transition | "pause" | "resume" | "share";
  /** The full name, as its menu item and to a screen reader. */
  readonly label: string;
  /** The words on its button, beside the board's title. */
  readonly shortLabel: string;
  /** A Material icon's name. */
  readonly icon: string;
  /** What to ask first, given the board's title, for a command that cannot be undone (INC-11d). */
  readonly confirm?: (boardTitle: string) => CommandConfirmation;
}

/** A question to put before a command runs. */
export interface CommandConfirmation {
  readonly title: string;
  readonly message: string;
  readonly confirmLabel: string;
}

const PAUSE: BoardCommand = { name: "pause", label: "Pause editing", shortLabel: "Pause editing", icon: "edit_off" };
const RESUME: BoardCommand = { name: "resume", label: "Resume editing", shortLabel: "Resume editing", icon: "edit" };
/** Opens the host's Share dialog when the board offers `arm:share` (SPEC-SHARE-01). */
const SHARE: BoardCommand = { name: "share", label: "Share board", shortLabel: "Share", icon: "share" };

/** In the order the menu lists them: what ends a board comes last. */
const TRANSITION_COMMANDS: readonly (BoardCommand & { name: Transition })[] = [
  { name: "publish", label: "Publish board", shortLabel: "Publish", icon: "publish" },
  { name: "lock", label: "Lock board", shortLabel: "Lock", icon: "lock" },
  { name: "unlock", label: "Unlock board", shortLabel: "Unlock", icon: "lock_open" },
  {
    name: "archive",
    label: "Archive board",
    shortLabel: "Archive",
    icon: "archive",
    confirm: (boardTitle) => ({
      title: "Archive board",
      message: `Archive "${boardTitle}"? It can still be viewed, but not changed. This cannot be undone.`,
      confirmLabel: "Archive",
    }),
  },
  {
    name: "discard",
    label: "Discard draft",
    shortLabel: "Discard",
    icon: "delete_sweep",
    confirm: (boardTitle) => ({
      title: "Discard draft",
      message: `Discard "${boardTitle}"? It moves to the archive, where it can be viewed but not changed. This cannot be undone.`,
      confirmLabel: "Discard",
    }),
  },
];

/** The step a person most likely wants next, when the board offers it. */
const NEXT_STEPS: ReadonlySet<Transition> = new Set<Transition>(["publish", "unlock"]);

/**
 * What the board bar shows, the same in every host: at most one main button, and a menu with the rest.
 * Transitions and sharing come from the board's links alone. While editing is paused the main button is
 * always the way back. Sharing sits after pausing and before what ends a board (SPEC-SHARE-01, decision 1).
 */
export function boardCommands(view: Pick<HostEditingView, "actions" | "paused" | "state">): {
  readonly main: BoardCommand | undefined;
  readonly more: readonly BoardCommand[];
} {
  const pausable = view.state === "open" || view.state === "guarded";
  const offered = TRANSITION_COMMANDS.filter((command) => view.actions.has(command.name));
  const main = pausable && view.paused ? RESUME : offered.find((command) => NEXT_STEPS.has(command.name));
  const rest = offered.filter((command) => command !== main);
  const more = view.actions.has("share") ? [SHARE, ...rest] : rest;
  return { main, more: pausable && !view.paused ? [PAUSE, ...more] : more };
}

const STATE_NAMES: Readonly<Record<string, string>> = {
  DRAFT: "Draft",
  PUBLISHED: "Published",
  LOCKED: "Locked",
  ARCHIVED: "Archived",
};

/** A board state in words; a state this version does not know shows as the server names it. */
export function boardStateName(state: string): string {
  return STATE_NAMES[state] ?? state;
}
