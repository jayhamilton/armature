# SPEC-SHARE-01: Share a board from the board's menu

Status: **asked for by the owner on 2026-12-28** ("put a plan together and implement" the sharing screen). Built in
the review pass, see `docs/increments/REVIEW-log.md`.

## Goal and vision outcome

A board's Owner, or an Org Admin, can see who a board is shared with, share it with a colleague, and take a share
back, in either host, without the API. Until now the guide said "There is no sharing screen yet".

## What is there already

- The backend is complete since INC-01c3: `GET /user` lists the members of the person's organization,
  `GET /roleAssignment?scope.id={board}` lists a board's shares, `POST /roleAssignment` shares, and
  `DELETE /roleAssignment/{id}` takes a share back. Sharing again answers `already-shared`; sharing with the board's
  owner is refused as an invalid request.
- A board offers `arm:share` only to someone with `board:share` on it, and core's `boardActions` already reads it as
  the `share` action. No host shows it.

## Parts

| Part | What |
| --- | --- |
| a | Core: a `SharingClient` for the four requests, `sharingView` to put a board's shares and its organization's members together, and a **Share board** command in the board bar's menu when the board offers `arm:share`. The fake board server answers `/user` and `/roleAssignment` as the backend does. |
| b | Both hosts: a **Share board** dialog opened from the menu. It lists who holds a role (name, email, role) with a **Remove** button on each, and below it a form to pick a member, pick Viewer, Editor, or Owner, and **Share**. A refusal shows its detail in the dialog. |
| c | A conformance scenario for both hosts, and the user guide's **Share a board** page rewritten around the dialog, keeping the API steps for scripts. |

## Decisions

1. **The command is in the board's menu, not a button of its own.** Sharing is less frequent than publishing, and the
   bar keeps one main button (INC-11c). It sits after **Pause editing** and before the commands that end a board.
2. **People are picked from the organization's members,** never typed. The backend only shares with active members of
   the board's organization, so a list cannot offer someone who would be refused. The board's owner and anyone who
   already holds a role are left out of the list, because sharing with them is refused.
3. **No change of role in place.** The backend has no `PATCH` on an assignment (SPEC-INC-01c3, decision 4). The dialog
   offers **Remove**, then **Share** again with the new role, as the problem page says. Doing both in one step could
   leave the person with no role if the second request failed.
4. **Sharing goes straight to the server, not through the sync outbox.** It is not part of the board's content, it
   needs the server's answer to show the right list, and the person waits for it in the dialog. With no connection
   the dialog shows the error and changes nothing.
5. **No confirmation before Remove.** It can be undone at once by sharing again, and the row disappears as the answer
   arrives.
6. **Only boards the server offers `arm:share` on show the command.** A board kept only in the browser has no links,
   so it shows none.

## Out of scope

Sharing with people outside the organization, sharing with a group, a link anyone can open, notifying the person
shared with, and the audit trail screen.

## Tests

Core unit tests for the client (paths, bodies, paging, refusals), `sharingView`, and the command's place in the menu.
`conformance/tests/sharing.spec.ts` (tagged `@links`) in both hosts: the menu offers **Share board** only with
`arm:share`; sharing adds the row and the server holds the assignment; sharing again with the same person is not
offered; **Remove** takes it away. The existing link scenarios list **Share board** in the menus they check.
