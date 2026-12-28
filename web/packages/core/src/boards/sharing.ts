import { ProblemError, readProblem } from "../problem/problem.js";

/** The roles a board can be shared as, in the order a host offers them (SPEC-SHARE-01). */
export const BOARD_ROLES = [
  { id: "board-viewer", name: "Viewer" },
  { id: "board-editor", name: "Editor" },
  { id: "board-owner", name: "Owner" },
] as const;
export type BoardRoleId = (typeof BOARD_ROLES)[number]["id"];

/** A member of the person's organization, as `GET /user` lists them. */
export interface Member {
  readonly id: string;
  readonly name?: string;
  readonly email?: string;
}

/** One person's role on one board, as `GET /roleAssignment` lists it. */
export interface RoleAssignment {
  readonly id: string;
  readonly href: string;
  readonly user: { readonly id: string; readonly name?: string };
  readonly role: { readonly id: string; readonly name?: string };
  readonly scope: { readonly id: string; readonly "@referredType"?: string };
}

/** What a host needs to share one board: its id on the server, where its `arm:share` link points, and its owner. */
export interface SharingTarget {
  readonly boardId: string;
  readonly shareHref: string;
  readonly ownerId?: string;
}

/** One line of the dialog's list: who holds which role on the board. */
export interface ShareRow {
  readonly assignment: RoleAssignment;
  readonly name: string;
  readonly email?: string;
  readonly roleName: string;
}

/** What the Share dialog shows: who holds a role now, and who it may still be shared with. */
export interface SharingView {
  readonly rows: readonly ShareRow[];
  readonly offered: readonly Member[];
}

export interface SharingClientOptions {
  /** Where the backend is; `""` behind the host's own proxy. */
  readonly baseUrl: string;
  /** Headers for a request, by method: the session's CSRF token on a change. */
  readonly headers?: (method: string) => Record<string, string>;
  readonly fetch?: typeof fetch;
}

/** The most a TMF 630 list returns in one page (the backend's limit). */
const PAGE = 100;

/**
 * Shares boards as the signed in person (SPEC-SHARE-01): the organization's members, a board's role assignments,
 * sharing, and taking a share back. Straight to the server, not through the sync outbox: the dialog waits for
 * the answer.
 *
 * @throws ProblemError for a refusal, such as `already-shared`, `invalid-request`, or `not-permitted`
 */
export class SharingClient {
  constructor(private readonly options: SharingClientOptions) {}

  /** Everyone in the person's organization. */
  members(): Promise<Member[]> {
    return this.all<Member>("/user");
  }

  /** Who holds a role on the board. */
  sharesOf(boardId: string): Promise<RoleAssignment[]> {
    return this.all<RoleAssignment>(`/roleAssignment?scope.id=${encodeURIComponent(boardId)}`);
  }

  /** Gives the member the role on the board, through the board's own `arm:share` link. */
  async share(target: SharingTarget, userId: string, roleId: BoardRoleId): Promise<RoleAssignment> {
    const body = { user: { id: userId }, role: { id: roleId }, scope: { "@referredType": "Board", id: target.boardId } };
    const response = await this.request("POST", target.shareHref, body);
    return (await response.json()) as RoleAssignment;
  }

  /** Takes the share back. */
  async unshare(assignment: RoleAssignment): Promise<void> {
    await this.request("DELETE", assignment.href);
  }

  /** The board's shares and its organization's members, put together for the dialog. */
  async view(target: SharingTarget): Promise<SharingView> {
    const [members, shares] = await Promise.all([this.members(), this.sharesOf(target.boardId)]);
    return sharingView(members, shares, target.ownerId);
  }

  private async all<T>(path: string): Promise<T[]> {
    const items: T[] = [];
    for (let offset = 0; ; offset += PAGE) {
      const separator = path.includes("?") ? "&" : "?";
      const response = await this.request("GET", `${path}${separator}offset=${offset}&limit=${PAGE}`);
      const page = (await response.json()) as T[];
      items.push(...page);
      const total = Number(response.headers.get("X-Total-Count") ?? items.length);
      if (page.length === 0 || items.length >= total) {
        return items;
      }
    }
  }

  private async request(method: string, href: string, body?: unknown): Promise<Response> {
    const doFetch = this.options.fetch ?? globalThis.fetch.bind(globalThis);
    const url = /^https?:\/\//.test(href) ? href : this.options.baseUrl + href;
    const response = await doFetch(url, {
      method,
      headers: {
        Accept: "application/json",
        ...(body === undefined ? {} : { "Content-Type": "application/json" }),
        ...this.options.headers?.(method),
      },
      ...(body === undefined ? {} : { body: JSON.stringify(body) }),
      credentials: "same-origin",
    });
    if (!response.ok) {
      throw new ProblemError(await readProblem(response));
    }
    return response;
  }
}

/**
 * The dialog's list and the people it may still offer: one row per assignment, named from the members where the
 * assignment carries no name, sorted by name; and the members who hold no role and do not own the board, because
 * the server refuses sharing with them (SPEC-SHARE-01, decision 2).
 */
export function sharingView(members: readonly Member[], shares: readonly RoleAssignment[], ownerId?: string): SharingView {
  const byId = new Map(members.map((member) => [member.id, member]));
  const rows = shares
    .map((assignment) => {
      const member = byId.get(assignment.user.id);
      const email = member?.email;
      return {
        assignment,
        name: assignment.user.name ?? member?.name ?? email ?? assignment.user.id,
        ...(email ? { email } : {}),
        roleName: roleName(assignment.role.id, assignment.role.name),
      };
    })
    .sort((a, b) => a.name.localeCompare(b.name));
  const holding = new Set(shares.map((assignment) => assignment.user.id));
  const offered = members
    .filter((member) => !holding.has(member.id) && member.id !== ownerId)
    .sort((a, b) => memberLabel(a).localeCompare(memberLabel(b)));
  return { rows, offered };
}

/** How a member reads in the list to pick from: name and email, or whichever there is. */
export function memberLabel(member: Member): string {
  if (member.name && member.email) return `${member.name} (${member.email})`;
  return member.name ?? member.email ?? member.id;
}

/** A role in words: Viewer, Editor, or Owner, or the server's own name for one this version does not know. */
export function roleName(roleId: string, serverName?: string): string {
  return BOARD_ROLES.find((role) => role.id === roleId)?.name ?? serverName ?? roleId;
}
