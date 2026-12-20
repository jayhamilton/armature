import type { BoardResource, Links } from "./board-resources.js";

/** The lifecycle transitions a board's links can offer, each a `POST` to `/board/{id}/{name}`. */
export const TRANSITIONS = ["publish", "discard", "lock", "unlock", "archive"] as const;
export type Transition = (typeof TRANSITIONS)[number];

/** Everything a board's links can offer a person (SPEC-INC-02, 02a scope 3). */
export const BOARD_ACTIONS = ["configure", "remove", "share", ...TRANSITIONS] as const;
export type BoardAction = (typeof BOARD_ACTIONS)[number];

/** What a board no server has answered with offers: what the hosts allowed before links (decision 13). */
const LOCAL_ACTIONS: ReadonlySet<BoardAction> = new Set<BoardAction>(["configure", "remove"]);

/**
 * The actions a person may take on this board now, read from its `_links` (`arm:lock` offers `lock`).
 * The server decides them from the board's state and the person's permissions, so a host that renders
 * only these never shows a control that would be refused, and never copies the server's rules.
 */
export function boardActions(board: Pick<BoardResource, "_links">): ReadonlySet<BoardAction> {
  if (!board._links) {
    return LOCAL_ACTIONS;
  }
  return new Set(BOARD_ACTIONS.filter((action) => offers(board._links!, action)));
}

export function isTransition(action: string): action is Transition {
  return (TRANSITIONS as readonly string[]).includes(action);
}

/** Only the `self` link: what a board shows while a transition waits for the server (decision 14). */
export function awaitingServer(links: Links | undefined): Links {
  return links?.self ? { self: links.self } : {};
}

function offers(links: Links, action: BoardAction): boolean {
  return links[`arm:${action}`] !== undefined;
}
