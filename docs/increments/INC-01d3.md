# INC-01d3: The React host signs in and syncs

Spec: [`.work/specs/SPEC-INC-01d.md`](../../.work/specs/SPEC-INC-01d.md), the INC-01d3 section, with
decisions 12 to 16 taken under [ADR-0025](../adr/0025-increments-proceed-without-approval.md).
Branch: `inc/01d3-react-sync`, from `main` at `8faf81d` (INC-01d2 merged, PR #18).

## 1. Goal and vision link

Give the React host's local first engine its backend. A person signs in through Armature's own issuer,
the outbox INC-01d2 filled is sent, changes made in another browser come in, offline is a visible
state, and a board changed elsewhere is a problem with remedies, never a silent overwrite. With no
backend the host works as before. Serves **Deliver anywhere** (a board made in one browser appears in
another) and **No assumptions** (the dialog offers what the problem's links offer).

## 2. What was built

### Core

| Piece | Contents |
| --- | --- |
| `backend-session.ts` | `connectTo`: one read of `/board` says signed in, signed out (`authentication-required`), offline, or standalone (decision 12). `sessionCredentials`: the `XSRF-TOKEN` cookie's value as `X-XSRF-TOKEN` on changes. `SIGN_IN_PATH` |
| `BoardSync` | Changes the store only after the network has answered, one change at a time, on the copy as it is then: an edit made while a request or a pull is out is kept (decision 15). A `401` stops a flush as `signed-out`, with the changes queued and no trouble on the board |
| Sync machine | A `signedOut` state (`SIGNED_IN`, `SIGNED_OUT`), and `startSyncMachine`, a handle hosts subscribe to without XState of their own |

### Backend

- `armature.identity.web-redirect-uris` (`ARMATURE_WEB_REDIRECT_URIS`): the issuer sends the browser
  back to a host's own address; by default React's 4200 and 4173 and Angular's 4300 (decision 13).
- The `XSRF-TOKEN` cookie is set on every request that comes with a session (decision 14). Spring
  Security's single page application setting writes it only when something reads the token, so
  before this the first change after signing in was refused.

### React host

- Vite's proxy, in dev and preview, passes the board resources, `/oauth2/authorization/**`,
  `/login/oauth2/**`, `/logout`, and `/help/problems/**` to `ARMATURE_BACKEND_URL` (default
  `http://localhost:8080`). The host's own `/login` stays its page.
- The login page looks for the backend first: signed in goes straight to the boards, signed out offers
  **Sign in**, standalone keeps the demo login.
- `SyncController` gives the repository the board API, runs the sync machine, pulls on start, focus,
  and reconnect, and redraws the boards when changes arrive. The repository's flush and pull no longer
  wait behind its screens' writes.
- `SyncStatus` in the toolbar: On this device, Sign in to sync, Syncing, Synced, Offline, Sync
  conflict, Sync error. The last two open the `ErrorPresenter`.
- `ErrorPresenter`: the problem's title, detail, field errors, and code, the host's remedy first
  (**Reapply my changes** for a conflict, **Discard my changes** for a refused change), then the
  problem's links (**Load the current version** reloads the board; **Read about this** opens the help
  page).
- **Log out** also ends the backend session. The boards stay in this browser (decision 16).

### Checks

- Conformance suite: four `@sync` scenarios against core's `FakeBoardServer` (two browsers, offline,
  conflict, sign in offered).
- A new workflow, **Sign in end to end**, runs the real backend and the React host together. A browser
  signs in as Alice on the issuer's own page, makes a board, the server has it, and a second browser
  shows it.

## 3. Diagrams changed

| Diagram | Change |
| --- | --- |
| [A web host signs in and syncs](../architecture/sequences/host-sign-in-and-sync.svg) (new) | The host finds the backend through its proxy, signs in, gets the CSRF cookie, and sends a change in the background |

## 4. Decisions

SPEC-INC-01d decisions 12 to 16: the backend found by asking for boards; the hosts' addresses in
configuration; the CSRF cookie for every session; store changes only after the network answers;
signing out keeps the boards here. ADR-0027 still covers the protocol.

## 5. Evidence

- `web/packages/core`: `npm test`, **93 tests, 0 failures** (84 before): an edit made while a change is
  out, and while a pull waits, is kept; `signed-out` keeps changes queued; the signed out state of the
  machine; the host handle; `connectTo` and `sessionCredentials`. `npm run catalog:check` passes.
- Backend: `BrowserSignInTest` (2): the issuer sends the browser back to 4173 and 4200 but refuses an
  unknown address; after signing in, the first read leaves the `XSRF-TOKEN` cookie, a change without
  the header is `403`, and with it `201`. Full suite: see the pull request's checks.
- By hand, here: backend jar and `vite preview` on 4173. With curl, through the proxy: `/board` is the
  `authentication-required` problem; `/oauth2/authorization/armature` goes to the issuer with
  `redirect_uri=http://localhost:4173/...`; signing in as Alice comes back to `http://localhost:4173/`;
  `/board` answers `200`; a create with `X-XSRF-TOKEN` answers `201`. With no backend the proxy answers
  `502`, which the host reads as standalone.
- React host: `tsc -b` and `npm run build` pass.
- Browser scenarios run only in CI (this environment cannot download a browser): the conformance suite
  and **Sign in end to end**, on the pull request.

## 6. Not done and why

- **Angular host:** INC-01d4. Until then it runs the suite with `--grep-invert @sync`.
- **Keep mine as a copy:** after 01d4. It needs a copy of a board with all its rows and gadgets, and a
  place in both hosts.
- **Help in the help panel, Ask the assistant:** the `ErrorPresenter` opens the help page in a new tab.
  The panel shows gadget help only; problem pages come with the user guide (01d5) and the assistant's
  problem handling.
- **Live updates:** another browser's change shows at the next pull (start, focus, reconnect), until
  INC-02's event feed.
- **One person per browser:** after signing out, the boards and any unsent changes stay. Someone else
  signing in on the same browser would send them as theirs. Clearing them safely needs a "who is
  signed in" read, which comes with the user resources' `me` (not planned yet).
- **Production hosting:** the proxy is Vite's. A deployment serves the host and the backend from one
  address (a reverse proxy) and sets `ARMATURE_WEB_REDIRECT_URIS`; no packaging for that yet.

## 7. Next increment's entry criteria

INC-01d4 (Angular on the same engine) can start when this is merged with every check green. It needs:
the Angular host on `IndexedDbBoardStore` and `BoardSync` (the 01d2 work, in Angular), the same proxy
paths in `ng serve`'s proxy configuration, `connectTo` on its login page, a sync status indicator and
`ErrorPresenter` from core's `presentProblem`, and the `@sync` scenarios passing on it.

Size: about 1,450 changed lines excluding the SVG, this report included (production 560, tests 280,
checks and workflow 220, docs and spec 260), under the 1,500 line guideline.
