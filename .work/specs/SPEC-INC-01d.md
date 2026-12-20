# SPEC-INC-01d: Board resources, part 4 (the UI becomes local first)

Status: **decided on 2026-12-20 under [ADR-0025](../../docs/adr/0025-increments-proceed-without-approval.md);
INC-01d1 merged (PR #17), INC-01d2 merged (PR #18), INC-01d3 merged (PR #19), INC-01d4a merged (PR #20), INC-01d4b merged (PR #21), INC-01d5 built.** The decisions were taken as recommended.
Branches: `inc/01d1-sync-engine` from `f06f3e3`; `inc/01d2-react-local-store` from `b38af7b`;
`inc/01d3-react-sync` from `8faf81d`; `inc/01d4a-shared-host-boards` from `ae6aea3`; `inc/01d4b-angular-sync` from `a2b20b4`; `inc/01d5-user-guide` from `c24207e`.

This is the last row of the INC-01 split in [SPEC-INC-01a](SPEC-INC-01a.md): "React first then
Angular: IndexedDB store and outbox in `@armature/core`, sync engine and XState sync machine,
`localStorage` migration, `ErrorPresenter`; first user guide build from `docs/help`". It also takes
over what the identity increments left for it: the hosts sign in and send the CSRF token
(decision 4 of SPEC-INC-01c).

## Goal

Make the UI work on a local copy that syncs with the board resources in the background, as the plan's
principle 6 ("Local first, with background sync to the backend") describes: edits apply at once and are
sent later, offline is a visible state, and a conflict is an RFC 9457 problem with working remediation,
never a silent overwrite. Standalone mode (no backend) keeps working.

## Vision outcome served

**Deliver anywhere:** a board created in one browser appears in another. **No assumptions:** the client
learns what went wrong, and what it can do about it, from the problem the server sends, not from status
codes it guesses at.

## How INC-01d is split (Decision 1)

The whole of 01d is several times the 1,500 line guideline (the React host alone holds about 1,000 lines
of board code to move onto the new store), so it runs as four parts, each with its own pull request and
report:

| Inc | Scope | Demo |
| --- | --- | --- |
| **01d1** (built first) | `@armature/core`: RFC 9457 problem reading and the framework free half of `ErrorPresenter`; an in house JSON Patch; `BoardApi` over the board resources; `BoardStore` port with an in memory adapter; `BoardSync` with an outbox; the XState *sync* machine. Backend: clients may choose the id of what they create, so a retried create is harmless | Node tests drive two `BoardSync` clients against a fake server: one creates a board offline, reconnects, and the other pulls it; a stale change becomes a `board-version-conflict` the client resolves by reapplying |
| 01d2, 01d3 | React host: `IndexedDbBoardStore`, the one time `localStorage` migration, signing in through the backend for frontend session (dev server proxy, CSRF header), the sync status indicator, `ErrorPresenter` component, Playwright demo in `web/conformance` (split in two, see below) | A board created in one browser appears in another; offline edits sync; a conflict shows working remediation |
| 01d4 | Angular host: the same, on the same core | The same demo, in Angular |
| 01d5 | First user guide build from `docs/help` with Docusaurus | The problem pages render as a site. Publishing it on GitHub Pages (so each problem `type` URI resolves) needs the owner to turn Pages on for the repository, so the build stops there and asks |

## INC-01d2 and after: the React part split again (2026-12-20)

Reading the React host before starting 01d2 showed its row was still two increments: putting the host on
the engine (storage, ids, migration, every board change going through `BoardSync`) is one, and talking to
the backend (signing in, the status indicator, drawing problems, the two browser demo) is another. So the
rest of 01d runs as:

| Inc | Scope | Demo |
| --- | --- | --- |
| **01d2** | Core: `IndexedDbBoardStore`, a `changeRowLayout` change, and the mapping between the hosts' board model (`IBoard`, numeric ids, rows of columns of gadgets) and board copies, with the `localStorage` migration. React: a `SyncedBoardRepository` behind the existing `IBoardRepository`, standalone (no backend), so every screen keeps working on IndexedDB | The conformance suite passes unchanged; boards survive a reload from IndexedDB; boards saved by the old version appear after the upgrade |
| 01d3 | React syncs with the backend: sign in through the backend for frontend session behind Vite's proxy, the CSRF header, the sync status indicator, an `ErrorPresenter` component with reload and reapply, a board resource stub in the conformance suite, and the two browser demo | A board created in one browser appears in another; offline edits sync; a conflict shows working remediation |
| 01d4 | Angular host: the same as 01d2 and 01d3, on the same core | The same demos, in Angular |
| 01d5 | First user guide build from `docs/help` (Docusaurus); stops before publishing to GitHub Pages | The problem pages render as a site |

Decisions taken for 01d2 (under ADR-0025):

8. **The hosts keep numeric ids on screen.** A board or gadget's number is the first 13 hex digits of its
   UUID (52 bits, safe in JavaScript), so no id table is stored. A board migrated from `localStorage`
   gets a UUID built from its old number, so its number, the last selected board, and its tabs stay the
   same.
9. **Tabs and the last selected board stay in this browser.** They are how one person arranges their
   screen, not part of the board, and the board resources have no place for them. They move from the old
   `boardCollection` blob to a small `boardPreferences` entry.
10. **A gadget's whole configuration travels as its `properties`:** `{ "gadget": <the host's gadget
    object> }`, with `@type` set to its `componentType` and `title` to its title. The server keeps
    properties as JSON it does not read, so nothing of the gadget is lost, and no gadget library is
    needed to rebuild it.
11. **The repository serializes its writes and every read waits for them,** so a screen that changes a
    board and reads it back sees its own change, as it did with synchronous `localStorage`.

## INC-01d4 split in two (2026-12-20)

The React host's board repository (INC-01d2) and sync controller (INC-01d3) are framework free apart
from `Observable` and the module they live in. Writing them again in Angular would double the code
the plan says lives once in core (principle 6: "Every host gets the same behavior because the store
and sync engine are framework free"). So 01d4 runs as:

| Inc | Scope | Demo |
| --- | --- | --- |
| **01d4a** | Core: `HostBoardRepository` (the hosts' board operations, as promises, over `BoardSync`, with preferences and the migration) and `HostSync` (connection, sync machine, pulls, remedies), moved from the React host. React wraps them; nothing on screen changes | The conformance suite and Sign in end to end pass unchanged |
| 01d4b | Angular host on the same two classes: its repository and sync controller as thin services, the indicator and `ErrorPresenter` as components, its login page, `ng serve`'s proxy, and the conformance suite run against Angular in CI | The `@sync` scenarios pass on Angular |

17. **Hosts share one board repository and one sync controller, in core.** A host wraps them in its own
    idiom and draws the indicator and the dialog; nothing else about boards is host code. Neither class
    carries a pattern tag: the catalog has no page for Repository or Mediator yet.

Decisions taken for 01d4b:

18. **The Angular repository asks for one redraw after every answer.** IndexedDB answers later than
    `localStorage` did, and a zoneless Angular app redraws only when told, so the wrapper schedules one
    coalesced `tick()` after the screen has used each answer, as the event service already does. No
    component changes for it.
19. **The Angular host's dev server listens on 4300 and proxies the backend paths,** set in
    `angular.json` and `proxy.conf.json`, and CI runs the conformance suite and Sign in end to end
    against it, as for React. The `LocalStorageBoardRepository` goes: the migration in core moves its
    boards.

## Scope of INC-01d5 (the first user guide build)

- `docs/site`: Docusaurus over `docs/help` (problems and gadgets), at GitHub Pages' address
  (`https://jayhamilton.github.io/armature/`), with problem pages at exactly their `type` URI paths.
- JSON-LD on every page from its front matter: a problem is a `DefinedTerm` with its `type` URI as
  `@id` and its code as `termCode`.
- A check, run with the build, that fails when a problem has no page at its path or the page lacks
  that JSON-LD; and a **User guide** workflow that builds the site on every change.
- Docs: `docs/site/README.md`, the help README, the dependency audit.

Out of scope: publishing to GitHub Pages (the owner turns Pages on; then a deploy job), opening problem
pages in the hosts' help panel, `search_help` and MCP help resources (with the assistant's help work),
`tasks/` and `concepts/` pages (as they are written), versioned docs.

Decisions taken for 01d5:

20. **The help pages stay as they are; the site adapts to them.** They are read as CommonMark (not
    MDX), and the site fills a missing title from the first heading and a problem's description from
    its "What happened" section, so the help panel and the backend, which read the same files, see no
    change.
21. **`trailingSlash: false`,** so `problems/<slug>` builds to `problems/<slug>.html`, which GitHub
    Pages serves at exactly `https://jayhamilton.github.io/armature/problems/<slug>`, the `type` URI.

## Scope of INC-01d3 (React syncs with the backend)

- **Core:** `connectTo` (one read of `/board` says signed in, signed out, offline, or standalone),
  `sessionCredentials` (the CSRF cookie's token as `X-XSRF-TOKEN` on changes), `SIGN_IN_PATH`, and
  `startSyncMachine`, a handle on the sync machine so hosts need no XState of their own. `BoardSync`
  keeps edits made while a request or a pull is out, and a `401` stops a flush as `signed-out` (a
  new machine state) without putting the board in trouble.
- **Backend:** `armature.identity.web-redirect-uris` (`ARMATURE_WEB_REDIRECT_URIS`), so the issuer
  sends the browser back to the host's own address, and the `XSRF-TOKEN` cookie set on every request
  with a session.
- **React host:** Vite's proxy (dev and preview) for the board resources and the sign in paths; the
  login page looks for the backend first; a `SyncController` gives the repository the board API and
  runs the machine, pulling on start, focus, and reconnect; the `SyncStatus` indicator in the
  toolbar; an `ErrorPresenter` dialog with the remedies; boards redraw when another browser's changes
  arrive; "Log out" ends the backend session.
- **Checks:** four `@sync` scenarios in the conformance suite against core's `FakeBoardServer` (two
  browsers, offline, conflict, sign in offered); one end to end scenario against the real backend in
  a new "Sign in end to end" workflow; backend tests for the redirect addresses and the CSRF cookie.
- **Docs:** sequence *A web host signs in and syncs*, the security page, the conformance README.

Out of scope of 01d3: the Angular host (01d4); "Keep mine as a copy" (after 01d4: it needs a copy of
a board with all its rows and gadgets, and a place in both hosts); opening a problem's help in the
help panel and "Ask the assistant" from the `ErrorPresenter` (with the user guide, 01d5, and the
assistant's problem handling); live updates from other browsers (INC-02's event feed).

Decisions taken for 01d3 (under ADR-0025):

12. **A host learns whether there is a backend by asking for boards,** not from a setting: `200` is
    signed in, Armature's `authentication-required` problem is signed out, a network failure is
    offline, and anything else (the dev proxy's `502`, a static host's `404`) is standalone. One build
    serves both modes, and standalone keeps working with no configuration.
13. **The issuer knows the hosts' addresses from configuration** (`armature.identity.web-redirect-uris`,
    defaulting to the three local dev addresses). The backend builds the address the browser comes
    back to from the request's `Host`, which the proxy keeps, so nothing else changes.
14. **The backend sets the CSRF cookie on every request that comes with a session.** Spring Security's
    single page application setting writes it only when something reads the token, and nothing on the
    server does, so without this the first change after signing in was refused.
15. **The engine changes the store only after the network answers, one change at a time,** and the
    host's flush and pull are not queued behind its screens' writes. Otherwise a slow request would
    hold up every screen, or the answer would overwrite an edit made while it was out.
16. **Signing out keeps the boards in this browser.** Their changes wait for the next sign in. One
    browser is one person's for now; clearing the copy on sign out would lose changes not yet sent.

## Scope of INC-01d1

### 1. Problems (`core/src/problem/`)

- `Problem`: the RFC 9457 members Armature sends (`type`, `title`, `status`, `detail`, `instance`,
  `code`, `errors[]`, `_links`).
- `ProblemError`, thrown by the API client for any problem response, and `readProblem(response)`, which
  also turns a non problem error response into an `internal-error` shaped problem, so callers handle one
  shape.
- `presentProblem(problem)`: the framework free half of `ErrorPresenter`. It returns what a host draws:
  a title, the detail, field errors with their JSON Pointers, and the remediation actions the problem's
  links offer (`help` becomes "Read about this", `current` becomes "Load the current version").
  Hosts render it in 01d2 and 01d3.

### 2. JSON Patch (`core/src/json-patch/`)

- `applyPatch(document, operations)`: RFC 6902 `add`, `remove`, `replace`, `move`, `copy`, `test`, on
  plain JSON, never changing its input. Written in house like the backend's `JsonPatch` (ADR-0007), with
  the RFC's own examples as tests. The sync engine applies edits to the local copy with it, and sends the
  same operations to the server.

### 3. `BoardApi` (`core/src/boards/board-api.ts`)

- The board resources as TypeScript: `BoardResource`, `RowResource`, `GadgetInstanceResource`, matching
  `BoardRepresentations`.
- `BoardApi`: list and read boards and gadget instances; create, patch (JSON Patch with `If-Match`), and
  delete boards; add and remove rows; place, patch, and remove gadget instances. Every response's `ETag`
  is returned as the board version. `fetch`, the base URL, and how a request is signed in (a bearer token,
  or the session cookie plus the CSRF header) are given to it, so a host and a test configure it the same
  way.

### 4. `BoardStore` and `BoardSync` (`core/src/boards/`)

- `BoardStore` (a port, because the IndexedDB adapter arrives in 01d2): keeps each board's local copy
  (its representation, its gadget instances, the version it is based on) and the outbox.
  `MemoryBoardStore` is the first adapter and the standalone default; a shared contract test
  (`board-store.contract.ts`) is ready for the second.
- `BoardSync`, the engine:
  - **Edits apply at once:** `createBoard`, `describeBoard`, `deleteBoard`, `addRow`, `removeRow`,
    `placeGadget`, `changeGadget`, `removeGadget` change the local copy and append a pending change to
    the outbox. Nothing waits on the network.
  - **Pending changes are requests:** method, path, body, and the board they belong to. Board details
    travel as JSON Patch (`application/json-patch+json`), as the plan says; rows and gadget instances
    are their own resources, so they travel as their own requests (Decision 3).
  - **`flush()`** sends the outbox in order, each change with `If-Match` on the board's last known
    version, and records the new version from each response. A network failure stops the flush and
    leaves the change queued (offline). A `412 board-version-conflict` stops it with the board in
    conflict.
  - **`pull()`** reads the server's boards and gadget instances and replaces every local copy that has no
    pending change; boards removed on the server and not changed here go away locally (Decision 5).
  - **Conflict remediation:** `reload(boardId)` drops this client's pending changes to the board and takes
    the server's copy; `reapply(boardId)` takes the server's copy, applies the pending changes to it again
    locally, and sends them on the new version (the plan's "reapply my changes"; JSON Patch on separate
    paths usually reapplies cleanly). "Keep mine as a copy" arrives with the hosts in 01d2 (Decision 4).
  - **Client chosen ids:** every create carries a new UUID, so a local copy never has to be renamed when
    the server answers (Decision 2).
- The *sync* machine (`syncMachine`, XState v5): states `idle`, `syncing`, `offline`, `conflict`,
  `error`, as the plan names them. A change or a reconnect starts a flush; a network failure goes to
  `offline` and retries on `ONLINE`; a conflict waits for `RELOAD` or `REAPPLY`; anything else is `error`
  with the problem. Hosts show its state as the status indicator in 01d2. The machine is the teaching
  example of an XState chart in core (`@pattern State`).

### 5. Backend: clients may choose ids

- `POST /board`, `POST /board/{id}/row`, and `POST /gadgetInstance` accept an optional `id`. It must be a
  UUID (`400 invalid-request` otherwise).
- A create whose id already names that resource, on a board the caller may read, answers `200` with the
  resource as it is, and changes nothing: a client that lost the first answer can send the same request
  again (Decision 2). The check comes before `If-Match`, because the retry carries the version from
  before its own first attempt.
- An id in use by anything else is `400 invalid-request`.
- `docs/api/tmf630-conformance.md` gains the row "Client chosen ids".

## Out of scope of INC-01d1 (and where it goes)

- Any host change, IndexedDB, the `localStorage` migration, signing the hosts in, the status indicator,
  and drawing `ErrorPresenter`: 01d2 (React) and 01d3 (Angular).
- "Keep mine as a copy": 01d2.
- The SSE feed of board events: with INC-02's domain events; until then a client pulls on start, on focus,
  on reconnect, and after a conflict (Decision 5).
- Lifecycle transitions queued offline: INC-02 adds them.
- The user guide build and its publication: 01d4.

## Files and modules touched (INC-01d1)

| Area | Files |
| --- | --- |
| Core | `src/problem/problem.ts`, `present-problem.ts`; `src/json-patch/json-patch.ts`; `src/boards/board-resources.ts`, `board-api.ts`, `board-store.ts`, `memory-board-store.ts`, `board-sync.ts`, `sync-machine.ts`; tests beside each, `board-store.contract.ts`, a fake server for the sync tests; `src/index.ts`; `package.json` (XState); `README.md` |
| Backend, board | `BoardController`, `BoardRowController`, `GadgetInstanceController`, `BoardService`, `BoardRepresentations` (optional `id` on the three creates) |
| Backend, tests | `ClientChosenIdApiTest` |
| Docs | `docs/api/tmf630-conformance.md`; sequence `board-sync.puml` (the plan's *board sync*: offline edit, reconnect, conflict, reapply); `docs/patterns/state.md` (the XState example); ADR-0027 (local first sync protocol: client ids, outbox of requests, pull until events); dependency audit (XState added to core) |
| Report | `docs/increments/INC-01d1.md` |

## Tests and checks that gate completion (INC-01d1)

- `web/packages/core`: `npm run build`, `npm test`, `npm run catalog:check`.
- Both hosts still build (they do not use the new code yet), in CI.
- `cd backend && ./mvnw -q test`, including the new API test; `docs/architecture/check-svg.sh`.

## Size (INC-01d1)

| Production | Tests | Docs | Total |
| --- | --- | --- | --- |
| about 750 (core 650, backend 100) | about 600 | about 200 | about 1,550 |

If it runs clearly past 2,000, `move` and `copy` in JSON Patch and the sync machine move to 01d2.

## Decisions taken

1. **Split 01d into four parts** (core, React, Angular, user guide). One increment would be several
   times the guideline, and each part has its own demo.
2. **Clients choose the ids of what they create** (UUIDs), and a create repeated with the same id
   answers `200` with what exists. The alternative, temporary ids renamed when the server answers,
   touches every reference in the local copy and the outbox and cannot make a retried create safe.
3. **The outbox holds requests, not only JSON Patch operations.** The board's own details are JSON Patch,
   as the plan says; rows and gadget instances are separate resources with their own methods, so a
   pending change is the request that will make it.
4. **Conflict remediation in core: reload and reapply.** "Keep mine as a copy" needs a new board with all
   its rows and gadgets copied, and a place in the UI to show it, so it arrives with the React host.
5. **Pull until there are events.** The plan's SSE feed of board events needs INC-02's domain events, so
   until then a client pulls the server's copy on start, focus, reconnect, and after a conflict. A board
   created in one browser then appears in another when it next pulls.
6. **IndexedDB is tested in a real browser,** in 01d2's Playwright suite. Node has no IndexedDB, and the
   usual stand in (`fake-indexeddb`) is not in the plan's dependency policy, so core keeps the store a port
   with a contract both adapters will pass.
7. **The hosts reach the backend through their dev server's proxy** (01d2), so the session cookie and the
   CSRF cookie are first party and no CORS credentials setting is needed.

## Amendments made during the build of INC-01d1 (2026-12-20)

Recorded here so the spec matches what was built; each is in the INC-01d1 report.

1. **Deleting a row or a gadget instance answers with the board's new `ETag`** (still `204`). Without it a
   client cannot send its next change on that board without reading it first.
2. **The outbox holds change kinds, not raw requests:** each pending change is a kind and its arguments,
   and `CHANGE_KINDS` maps a kind to how it changes the local copy and to its request. That is what lets
   `reapply` apply a change again on a newer copy; the request is derived when it is sent.
3. **A gadget change travels as JSON Patch** (`add` on each member given), not merge patch, so changing
   `properties` replaces them exactly.
4. **A board deleted here stays as a hidden tombstone until the server accepts the delete,** so a conflict
   on the delete can still be reloaded or reapplied.
5. **`presentProblem` carries no pattern tag:** it reads links, which is not a design pattern of its own.
6. **Core is version 0.2.0,** so the hosts' lock files pick up its new dependency (XState). Both host lock
   files changed by that one entry.
7. **Size:** about 2,270 changed lines excluding SVG, lock files, and the spec, past the 2,000 stop line.
   The cut the spec named (JSON Patch `move` and `copy`, and the sync machine) would save under 200 lines
   and leave the engine without the state a host shows, so the increment was kept whole; the report says so.
