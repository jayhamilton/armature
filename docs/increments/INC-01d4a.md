# INC-01d4a: One board repository and one sync controller for every host

Spec: [`.work/specs/SPEC-INC-01d.md`](../../.work/specs/SPEC-INC-01d.md), "INC-01d4 split in two",
decision 17, taken under [ADR-0025](../adr/0025-increments-proceed-without-approval.md).
Branch: `inc/01d4a-shared-host-boards`, from `main` at `ae6aea3` (INC-01d3 merged, PR #19).

## 1. Goal and vision link

Before the Angular host joins the engine, move what the React host built around it into
`@armature/core`, so the second host reuses it rather than copies it. Serves the plan's principle 6
("every host gets the same behavior because the store and sync engine are framework free") and
**Deliver anywhere**: the next host is a thin wrapper, not a port.

## 2. What was built

| Piece | Contents |
| --- | --- |
| `HostBoardRepository` (core) | The hosts' board operations (`getBoards`, `createBoard`, `addGadget`, `replaceBoardRows`, ...) as promises over `BoardSync`, with the browser preferences, the one time `localStorage` migration, serialized writes, and `connect`, `flush`, `pull`, `reload`, `reapply`. Moved from the React host; preferences go through a `PreferenceStorage` (`localStorage` in a browser) |
| `HostSync` (core) | The sync controller: `connectTo`, the board API with the session's credentials, the sync machine, pulls on start, focus, and reconnect, sign in and out, and the conflict remedies. It reaches the browser through a small `HostEnvironment` (events, cookies, navigation) |
| React host | `synced-board.repository.ts` wraps `HostBoardRepository` in `Observable`s; `sync-controller.ts` is a `HostSync` with a `view$` for the indicator. Nothing on screen changes |

## 3. Diagrams changed

None. *A web host signs in and syncs* names `SyncController`, which is still the React host's name
for its `HostSync`.

## 4. Decisions

Decision 17: hosts share one board repository and one sync controller, in core; neither carries a
pattern tag yet, because the catalog has no page for Repository or Mediator.

## 5. Evidence

- `web/packages/core`: `npm test`, **99 tests, 0 failures** (93 before). New: the repository creates,
  configures, and reads back a board at once, migrates the old blob keeping numbers, announces
  changes, sends them once connected, and pulls; it works for a visit when the store cannot open. The
  controller offers sign in when the backend asks for it, syncs once signed in, and resolves a
  conflict by reapplying. `npm run catalog:check` passes.
- React host: `tsc -b` and `npm run build` pass.
- The conformance suite (all `@sync` scenarios included) and Sign in end to end: on the pull request.

## 6. Not done and why

- **The Angular host** still keeps its boards in `localStorage`: INC-01d4b.

## 7. Next increment's entry criteria

INC-01d4b can start when this is merged with every check green. It needs: an Angular repository
service over `HostBoardRepository` provided as `BOARD_REPOSITORY`, a sync controller service over
`HostSync` that redraws through the event service, the indicator and `ErrorPresenter` as Angular
components, the login page looking for the backend, `ng serve`'s proxy, and the conformance suite run
against the Angular host in CI.

Size: about 1,250 changed lines, under the 1,500 guideline, most of them moved: about 435 lines leave
the React host, and about 430 arrive in core with 170 lines of tests, plus this report and the spec.
