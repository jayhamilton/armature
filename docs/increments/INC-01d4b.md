# INC-01d4b: The Angular host signs in and syncs

Spec: [`.work/specs/SPEC-INC-01d.md`](../../.work/specs/SPEC-INC-01d.md), the 01d4b row of "INC-01d4
split in two", with decisions 18 and 19 taken under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md).
Branch: `inc/01d4b-angular-sync`, from `main` at `a2b20b4` (INC-01d4a merged, PR #20).

## 1. Goal and vision link

Bring the Angular host to where React is: boards in IndexedDB on core's engine, the old
`localStorage` blob moved in, sign in through Armature's issuer, background sync, the sync status
indicator, and the conflict dialog. Serves **Deliver anywhere** and the plan's Liskov principle at the
UI level: the same conformance scenarios now pass on both hosts, in CI.

## 2. What was built

| Piece | Contents |
| --- | --- |
| `SyncedBoardRepository` | An injectable over core's `HostBoardRepository`, provided as `BOARD_REPOSITORY`. Each answer is followed by one coalesced `tick()`, because IndexedDB answers later than `localStorage` did and the app is zoneless (decision 18) |
| `SyncController` | An injectable over core's `HostSync`; what the indicator shows is a signal; changes from elsewhere redraw through the event service |
| `SyncStatusComponent` | The indicator in the toolbar, the same states and words as React's |
| `ErrorPresenterComponent` | A Material dialog drawing core's `presentProblem`: the host's remedy first (Reapply my changes, Discard my changes), then the problem's links (Load the current version reloads; Read about this opens the help page) |
| Login, menu, home | The login page looks for the backend first (as React's does); **Log out** ends the backend session; the home page connects |
| `angular.json`, `proxy.conf.json` | `ng serve` on 4300, passing the board resources and the sign in paths to the backend (decision 19) |
| `BoardService.saveNewGadgetToBoard` | Chooses the column from the board on screen and adds at once, the fix React got in INC-01d2 |
| Removed | `LocalStorageBoardRepository`: core's migration moves its boards |

Two amendments came from the first CI runs against Angular:

- A signed in backend session also sets the `PRINCIPAL` entry the toolbar's `*checkPermissions` looks
  for, which before only the demo login set; without it the toolbar stayed empty after signing in.
  The directive goes when links decide what shows (INC-02).
- `HostBoardRepository` (core) gives tabs the current title of each board they pair. Tabs kept a copy
  of the title, which went stale when a board was renamed elsewhere; the conflict scenario showed the
  old title on Angular until this changed.

### CI

- **Web conformance** gains an `angular` job (Linux and Windows) running the whole suite against
  `ng serve`, `@sync` scenarios included. Until now only React ran it in CI.
- **Sign in end to end** runs for each host (`sign-in (react)`, `sign-in (angular)`).

## 3. Diagrams changed

None. *A web host signs in and syncs* describes both hosts; Angular's dev server is the proxy there.

## 4. Decisions

Decisions 18 (one redraw after every repository answer) and 19 (`ng serve` on 4300 with the proxy,
and Angular in CI), in the spec.

## 5. Evidence

- Angular host: `ng build` passes. Unit tests (`ng test`, Karma): on the pull request.
- By hand, here: the backend jar and `ng serve`. Through 4300, `/board` is the
  `authentication-required` problem, `/oauth2/authorization/armature` sends the browser to the issuer
  with `redirect_uri=http://localhost:4300/login/oauth2/code/armature`, and `/login` is still the
  host's own page.
- `web/packages/core`: **99 tests, 0 failures**, one more assertion (tabs follow a rename).
- CI, final run: the whole conformance suite passes against Angular, 17 scenarios on Linux and
  Windows, `@sync` included; Sign in end to end passes for React and Angular; the Angular unit tests
  pass. One assistant scenario on Angular ("the board list switches to the board picked") failed once
  and passed on its retry; the suite allows one retry in CI.

## 6. Not done and why

- **The `*checkPermissions` directive** still decides whether toolbar buttons show, from
  `sessionStorage`. The plan replaces it with links from `AccessPolicy` (INC-02).
- **A flaky assistant scenario on Angular:** it passed on its retry. Reads now wait for IndexedDB,
  so a step can see the screen a moment before it redraws; worth a look if it fails again.
- The rest is as INC-01d3 lists it: Keep mine as a copy, help in the help panel, live updates, one
  person per browser.

## 7. Next increment's entry criteria

INC-01d5 (the first user guide build from `docs/help`) can start when this is merged with every check
green. It builds the problem and gadget pages as a site, checks the build in CI, and stops before
publishing to GitHub Pages, which needs the owner to turn Pages on.

Size: about 1,000 changed lines (Angular 560 with the repository removed, CI 140, core 10, spec, report,
and README 300), under the 1,500 guideline.
